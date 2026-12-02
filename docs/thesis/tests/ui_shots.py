"""Chụp ảnh giao diện DryFood phục vụ Chương 4 của khóa luận.

Chỉ chạy trên môi trường cục bộ:
  - backend  http://localhost:8080
  - frontend http://localhost:5173

Thông tin đăng nhập lấy từ biến môi trường, KHÔNG ghi vào ảnh hay mã nguồn:
  DF_ADMIN_EMAIL / DF_ADMIN_PASSWORD  (tài khoản quản trị)
  DF_CUST_EMAIL / DF_CUST_PASSWORD    (tài khoản khách dùng để chụp giỏ hàng, đặt hàng)

Ảnh lưu vào docs/thesis/evidence/shots/<slug>.png
"""
import json
import os
import time
import re
import sys
import urllib.error
import urllib.request

from playwright.sync_api import sync_playwright

BASE = "http://localhost:5173"
API = "http://localhost:8080"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "evidence", "shots")
OUT = os.path.abspath(OUT)
os.makedirs(OUT, exist_ok=True)

VIEW = {"width": 1440, "height": 900}


def shot(page, slug, full=False, wait=900):
    page.wait_for_timeout(wait)
    path = os.path.join(OUT, slug + ".png")
    page.screenshot(path=path, full_page=full)
    print("  ->", slug + ".png")


def api(path, body=None, token=None, method=None):
    url = API + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method or ("POST" if data else "GET"))
    req.add_header("Accept", "application/json")
    if data:
        req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            raw = r.read().decode("utf-8")
            return r.status, (json.loads(raw) if raw.strip().startswith(("{", "[")) else raw)
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            return e.code, json.loads(raw)
        except Exception:  # noqa: BLE001
            return e.code, raw


def login(email, password):
    code, data = api("/api/auth/login", {"email": email, "password": password})
    if code != 200 or not isinstance(data, dict) or "token" not in data:
        return None
    return data


def clear_storage(page):
    page.goto(BASE + "/login", wait_until="domcontentloaded")
    page.evaluate("() => { localStorage.clear(); }")


def seed_session(page, session):
    """Đặt token + user vào localStorage đúng như AuthContext đọc."""
    page.goto(BASE + "/login", wait_until="domcontentloaded")
    user = {k: session.get(k) for k in ("id", "name", "email", "role", "customerId", "phone", "address")}
    user = {k: (v if v is not None else "") for k, v in user.items()}
    page.evaluate(
        "([t, u]) => { localStorage.setItem('df_token', t); localStorage.setItem('df_user', u); }",
        [session["token"], json.dumps(user, ensure_ascii=False)],
    )


def form_login(page, email, password):
    page.goto(BASE + "/login", wait_until="networkidle")
    page.fill('input[type="email"]', email)
    page.fill('input[type="password"]', password)
    page.click('button[type="submit"]')
    page.wait_for_timeout(2200)


def pick_product(page):
    """Lấy id + tên sản phẩm thật từ API để mở trang chi tiết."""
    code, data = api("/api/products?page=0&size=1")
    items = data.get("items") if isinstance(data, dict) else data
    return items[0]["id"], items[0]["name"]


def main():
    admin_email = os.getenv("DF_ADMIN_EMAIL", "admin@dryfood.vn")
    admin_pw = os.getenv("DF_ADMIN_PASSWORD", "")
    cust_email = os.getenv("DF_CUST_EMAIL", "")
    cust_pw = os.getenv("DF_CUST_PASSWORD", "")
    if not (cust_email and cust_pw):
        # Tạo tài khoản khách thử trên CSDL phát triển cục bộ (được phép theo đề cương).
        suffix = str(int(time.time()))[-7:]
        cust_email = "shots_%s@dryfood.test" % suffix
        cust_pw = "Shot%s!demo" % suffix
        code, data = api("/api/auth/register", {
            "name": "Khách xem giao diện", "email": cust_email, "password": cust_pw,
            "phone": "0900000000", "address": "1 Đường Thử Nghiệm, TP.HCM",
        })
        print("[0] Tạo tài khoản khách thử:", code)

    width_report = []
    with sync_playwright() as p:
        browser = p.chromium.launch(channel="chrome", headless=True)
        ctx = browser.new_context(viewport=VIEW, device_scale_factor=2, locale="vi-VN")
        page = ctx.new_page()

        # ---------- 1. Khu cửa hàng (công khai, không cần đăng nhập) ----------
        print("[1] Cửa hàng công khai")
        clear_storage(page)
        page.goto(BASE + "/store", wait_until="networkidle", timeout=60000)
        shot(page, "01_store_home", full=False, wait=1500)
        shot(page, "02_store_home_full", full=True, wait=600)

        # danh sách sản phẩm + tìm kiếm
        page.goto(BASE + "/store?q=hat", wait_until="networkidle")
        shot(page, "03_store_search", wait=1400)

        pid, pname = pick_product(page)
        page.goto(BASE + "/store/product/%d" % pid, wait_until="networkidle")
        shot(page, "04_store_product_detail", full=True, wait=1600)

        # trợ lý ảo
        try:
            page.click('button[aria-label="Mở trợ lý DryFood"]', timeout=5000)
            page.wait_for_timeout(900)
            page.fill('input[aria-label="Câu hỏi cho trợ lý"]', "phí giao hàng bao nhiêu")
            page.click('button[aria-label="Gửi"]')
            shot(page, "05_store_assistant", wait=2600)
        except Exception as e:  # noqa: BLE001
            print("   (bỏ qua trợ lý ảo:", str(e)[:80], ")")

        # ---------- 2. Đăng nhập / đăng ký ----------
        print("[2] Đăng nhập và đăng ký")
        page.goto(BASE + "/login", wait_until="networkidle")
        shot(page, "06_login", wait=1200)
        page.goto(BASE + "/register", wait_until="networkidle")
        shot(page, "07_register", wait=1200)

        # ---------- 3. Khách hàng: giỏ hàng, đặt hàng, đơn của tôi ----------
        if cust_email and cust_pw:
            print("[3] Khách hàng")
            sess = login(cust_email, cust_pw)
            if sess:
                seed_session(page, sess)
                # thêm 2 sản phẩm vào giỏ bằng API để dựng đúng dữ liệu thật
                code, prods = api("/api/products?page=0&size=2")
                items = prods.get("items") if isinstance(prods, dict) else prods
                cart = [
                    {
                        "productId": it["id"], "name": it["name"], "price": it["price"],
                        "unit": it.get("unit") or "goi", "imageUrl": it.get("imageUrl") or "",
                        "stock": it.get("stock"), "quantity": 2,
                    }
                    for it in items
                ]
                page.goto(BASE + "/store", wait_until="networkidle")
                page.evaluate("(c) => localStorage.setItem('df_cart', JSON.stringify(c))", cart)
                page.goto(BASE + "/store", wait_until="networkidle")
                try:
                    page.click('button[aria-label^="Mở giỏ hàng"]', timeout=5000)
                    shot(page, "08_store_cart", wait=1600)
                    page.keyboard.press("Escape")
                except Exception as e:  # noqa: BLE001
                    print("   (bỏ qua giỏ hàng:", str(e)[:80], ")")

                page.goto(BASE + "/store/checkout", wait_until="networkidle")
                shot(page, "09_store_checkout", full=True, wait=1600)

                # Đặt hàng thật qua giao diện để trang "Đơn của tôi" có dữ liệu.
                try:
                    page.get_by_role("button", name=re.compile("^Đặt hàng$", re.I)).first.click(timeout=8000)
                    page.wait_for_timeout(3200)
                    shot(page, "09b_store_order_success", wait=900)
                except Exception as e:  # noqa: BLE001
                    print("   (bỏ qua đặt hàng:", str(e)[:90], ")")

                page.goto(BASE + "/store/orders", wait_until="networkidle")
                shot(page, "10_store_my_orders", full=True, wait=1800)

                # mở chi tiết một đơn để thấy dòng thời gian trạng thái
                try:
                    page.locator("tbody tr").first.click(timeout=6000)
                    shot(page, "10b_store_order_timeline", full=True, wait=1600)
                except Exception as e:  # noqa: BLE001
                    print("   (bỏ qua chi tiết đơn khách:", str(e)[:90], ")")
                page.goto(BASE + "/store/profile", wait_until="networkidle")
                shot(page, "11_store_profile", full=True, wait=1400)
            else:
                print("   !! không đăng nhập được tài khoản khách, bỏ qua nhóm 3")
        else:
            print("[3] BỎ QUA: chưa đặt DF_CUST_EMAIL / DF_CUST_PASSWORD")

        # ---------- 4. Khu quản trị ----------
        if admin_pw:
            print("[4] Khu quản trị")
            sess = login(admin_email, admin_pw)
            if sess:
                seed_session(page, sess)
                for slug, path, full in [
                    ("12_admin_dashboard", "/admin", True),
                    ("12b_admin_dashboard_viewport", "/admin", False),
                    ("13_admin_products", "/admin/products", False),
                    ("14_admin_customers", "/admin/customers", False),
                    ("15_admin_orders", "/admin/orders", False),
                    ("16_admin_vouchers", "/admin/vouchers", True),
                    ("17_admin_analytics", "/admin/analytics", False),
                ]:
                    page.goto(BASE + path, wait_until="networkidle", timeout=60000)
                    shot(page, slug, full=full, wait=2200)

                # hộp thoại thêm sản phẩm (không bấm lưu)
                page.goto(BASE + "/admin/products", wait_until="networkidle")
                page.wait_for_timeout(1500)
                try:
                    page.get_by_role("button", name=re.compile("Thêm", re.I)).first.click(timeout=6000)
                    shot(page, "18_admin_product_form", wait=1400)
                    page.keyboard.press("Escape")
                except Exception as e:  # noqa: BLE001
                    print("   (bỏ qua hộp thoại sản phẩm:", str(e)[:80], ")")

                # chi tiết đơn + dòng thời gian
                try:
                    page.goto(BASE + "/admin/orders", wait_until="networkidle")
                    page.wait_for_timeout(1600)
                    page.locator("table tbody tr").first.click(timeout=6000)
                    shot(page, "19_admin_order_detail", full=True, wait=1800)
                except Exception as e:  # noqa: BLE001
                    print("   (bỏ qua chi tiết đơn:", str(e)[:80], ")")

                # đăng nhập lại bằng form thật để chụp luồng đăng nhập quản trị
                clear_storage(page)
                form_login(page, admin_email, admin_pw)
                shot(page, "20_admin_login_flow", wait=1200)
            else:
                print("   !! không đăng nhập được tài khoản quản trị, bỏ qua nhóm 4")
        else:
            print("[4] BỎ QUA: chưa đặt DF_ADMIN_PASSWORD")

        browser.close()

    files = sorted(f for f in os.listdir(OUT) if f.endswith(".png"))
    print("\nTổng số ảnh: %d" % len(files))
    for f in files:
        from pathlib import Path
        sz = Path(os.path.join(OUT, f)).stat().st_size
        width_report.append((f, sz))
        print("  %-32s %8d B" % (f, sz))
    return 0


if __name__ == "__main__":
    sys.exit(main())
