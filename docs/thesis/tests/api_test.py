# -*- coding: utf-8 -*-
"""Kiểm thử API thật trên backend cục bộ (http://localhost:8080).

Chỉ đọc/ghi trên cơ sở dữ liệu phát triển cục bộ. Không ghi mật khẩu thật
vào báo cáo: tài khoản kiểm thử được sinh ngẫu nhiên mỗi lần chạy, mật khẩu
của tài khoản quản trị đọc từ biến môi trường DF_ADMIN_PASSWORD.

Kết quả ghi ra docs/thesis/evidence/api_test_result.md và .json
"""
import json
import os
import random
import string
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

BASE = os.environ.get("DF_BASE", "http://localhost:8080")
ADMIN_EMAIL = os.environ.get("DF_ADMIN_EMAIL", "admin@dryfood.vn")
ADMIN_PASSWORD = os.environ.get("DF_ADMIN_PASSWORD", "")

RESULTS = []


def call(method, path, token=None, body=None, expect=None, accept="application/json"):
    url = BASE + urllib.parse.quote(path, safe="/?=&%")
    data = None
    headers = {"Accept": accept}
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json; charset=UTF-8"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    t0 = time.time()
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            raw = r.read()
            code = r.status
    except urllib.error.HTTPError as e:
        raw = e.read()
        code = e.code
    except Exception as e:  # noqa: BLE001
        raw = ("LỖI KẾT NỐI: " + str(e)).encode("utf-8")
        code = 0
    ms = int((time.time() - t0) * 1000)
    try:
        payload = json.loads(raw.decode("utf-8")) if raw else None
    except Exception:  # noqa: BLE001
        payload = raw.decode("utf-8", "replace")[:400]
    ok = (code == expect) if expect is not None else (200 <= code < 300)
    RESULTS.append(
        {
            "method": method,
            "path": path,
            "status": code,
            "expect": expect,
            "ms": ms,
            "ok": ok,
        }
    )
    print(("PASS" if ok else "FAIL") + "  %-6s %-58s -> %s (%d ms)" % (method, path, code, ms))
    return code, payload


def rand(n=6):
    return "".join(random.choice(string.ascii_lowercase + string.digits) for _ in range(n))


def main():
    suffix = rand()
    email = "kt_%s@dryfood.test" % suffix

    # ---------- Nhóm 1: xác thực ----------
    code, reg = call("POST", "/api/auth/register", body={
        "name": "Khách kiểm thử",
        "email": email,
        "password": "matkhau123",
        "phone": "0901234567",
        "address": "12 Nguyễn Trãi, Hà Nội",
    }, expect=201)
    user_token = (reg or {}).get("token")

    call("POST", "/api/auth/register", body={
        "name": "Trùng email",
        "email": email,
        "password": "matkhau123",
    }, expect=400)

    call("POST", "/api/auth/register", body={
        "name": "Thiếu mật khẩu",
        "email": "thieu_%s@dryfood.test" % suffix,
    }, expect=400)

    call("POST", "/api/auth/login", body={"email": email, "password": "sai_mat_khau"}, expect=401)

    code, login = call("POST", "/api/auth/login", body={"email": email, "password": "matkhau123"})
    user_token = (login or {}).get("token") or user_token

    call("GET", "/api/auth/me", token=user_token)
    call("GET", "/api/auth/me", token="token_khong_hop_le", expect=401)
    call("GET", "/api/auth/me", expect=401)

    # ---------- Nhóm 2: sản phẩm, tìm kiếm, lọc ----------
    call("GET", "/api/products")
    call("GET", "/api/products/categories")
    call("GET", "/api/products?q=gạo")
    call("GET", "/api/products?category=Đồ khô")
    call("GET", "/api/products?sort=price&order=asc&page=1&size=5")
    call("GET", "/api/products?sort=khong_ton_tai", expect=400)
    call("GET", "/api/products/1")
    call("GET", "/api/products/999999", expect=404)

    # ---------- Nhóm 3: phân quyền ----------
    call("GET", "/api/dashboard/summary", token=user_token, expect=401)
    call("GET", "/api/customers", token=user_token, expect=401)
    call("POST", "/api/products", token=user_token, body={
        "name": "Sản phẩm thử", "sku": "KT-" + suffix, "price": 1000, "stock": 5,
    }, expect=401)
    call("DELETE", "/api/products/1", token=user_token, expect=401)

    # ---------- Nhóm 4: đơn hàng của khách ----------
    code, products = call("GET", "/api/products?page=1&size=3")
    items = (products or {}).get("items") if isinstance(products, dict) else products
    items = items or []
    order_body = {
        "items": [
            {"productId": it["id"], "quantity": 1} for it in items[:2]
        ],
        "note": "Đơn kiểm thử tự động",
        "paymentMethod": "COD",
    }
    stock_before = {it["id"]: it["stock"] for it in items[:2]}
    code, order = call("POST", "/api/orders", token=user_token, body=order_body, expect=201)
    order_id = (order or {}).get("id")
    order_code = (order or {}).get("orderCode")
    print("     -> mã đơn kiểm thử:", order_code)

    call("POST", "/api/orders", token=user_token, body={
        "items": [{"productId": items[0]["id"], "quantity": 999999}],
    }, expect=400)
    call("POST", "/api/orders", token=user_token, body={"items": []}, expect=400)
    call("POST", "/api/orders", body=order_body, expect=401)

    if order_id:
        call("GET", "/api/orders", token=user_token)
        call("GET", "/api/orders/%d" % order_id, token=user_token)
        call("GET", "/api/orders/%d/timeline" % order_id, token=user_token)

    # kiểm tra tồn kho đã giảm
    for pid, before in stock_before.items():
        _, p = call("GET", "/api/products/%d" % pid)
        if isinstance(p, dict):
            print("     -> tồn kho %s: %s -> %s" % (p.get("sku"), before, p.get("stock")))

    # ---------- Nhóm 5: voucher ----------
    call("GET", "/api/vouchers", token=user_token)
    call("GET", "/api/vouchers/discount?code=KHONGCO&orderTotal=200000", token=user_token)
    call("POST", "/api/vouchers", token=user_token, body={
        "code": "KT" + suffix.upper(), "type": "PERCENT", "value": 10,
    }, expect=401)

    # ---------- Nhóm 6: đánh giá ----------
    call("GET", "/api/reviews?productId=%d" % items[0]["id"])
    call("POST", "/api/reviews", token=user_token, body={
        "productId": items[0]["id"], "rating": 5, "comment": "Sản phẩm tốt, kiểm thử tự động",
    })
    call("POST", "/api/reviews", token=user_token, body={
        "productId": items[0]["id"], "rating": 9, "comment": "Sai số sao",
    }, expect=400)

    # ---------- Nhóm 7: trợ lý ảo ----------
    call("GET", "/api/assistant/chat?q=ph%C3%AD%20giao%20h%C3%A0ng")
    call("GET", "/api/assistant/chat?q=")
    if order_code:
        code, ans = call("GET", "/api/assistant/chat?q=" + order_code, token=user_token)
        txt = json.dumps(ans, ensure_ascii=False)[:200] if ans else ""
        print("     -> trả lời tra cứu đơn:", txt)

    # ---------- Nhóm 8: quản trị (cần mật khẩu admin) ----------
    admin_token = None
    if ADMIN_PASSWORD:
        code, adm = call("POST", "/api/auth/login", body={
            "email": ADMIN_EMAIL, "password": ADMIN_PASSWORD,
        })
        admin_token = (adm or {}).get("token")
        if admin_token:
            call("GET", "/api/dashboard/summary", token=admin_token)
            call("GET", "/api/dashboard/revenue-last-7-days", token=admin_token)
            call("GET", "/api/dashboard/top-products", token=admin_token)
            call("GET", "/api/dashboard/orders-by-status", token=admin_token)
            call("GET", "/api/dashboard/inventory-low", token=admin_token)
            call("GET", "/api/customers", token=admin_token)
            call("GET", "/api/analytics/snapshot?days=30", token=admin_token)
            call("GET", "/api/analytics/segments/VIP/customers", token=admin_token)
            call("GET", "/api/analytics/export/csv?days=7", token=admin_token,
                 accept="text/csv")
            # Các đường dẫn dưới đây do frontend gọi nhưng backend KHÔNG cài đặt.
            # Ghi nhận trung thực để báo cáo phần khác biệt giữa tài liệu và mã nguồn.
            for dead in ("/api/analytics/rfm", "/api/analytics/forecast?days=30",
                         "/api/analytics/demand", "/api/analytics/insights",
                         "/api/analytics/recommend?productId=%d" % items[0]["id"]):
                call("GET", dead, token=admin_token, expect=500)
            call("GET", "/api/export/orders.csv", token=admin_token, accept="text/csv")
            call("GET", "/api/export/order-items.csv", token=admin_token, accept="text/csv")
            call("GET", "/api/export/products.csv", token=admin_token, accept="text/csv")
            new_sku = "KT" + suffix.upper()
            code, prod = call("POST", "/api/products", token=admin_token, body={
                "name": "Sản phẩm kiểm thử", "sku": new_sku, "category": "Kiểm thử",
                "unit": "gói", "price": 25000, "stock": 10,
                "description": "Tạo bởi script kiểm thử",
            })
            new_id = (prod or {}).get("id")
            call("POST", "/api/products", token=admin_token, body={
                "name": "Trùng SKU", "sku": new_sku, "price": 1, "stock": 1,
            }, expect=409)
            if new_id:
                call("PUT", "/api/products/%d" % new_id, token=admin_token, body={
                    "name": "Sản phẩm kiểm thử (sửa)", "sku": new_sku,
                    "category": "Kiểm thử", "unit": "gói", "price": 26000, "stock": 10,
                })
                call("PUT", "/api/products/%d/stock?delta=-5" % new_id, token=admin_token)
                call("PUT", "/api/products/%d/stock?delta=-100" % new_id, token=admin_token, expect=400)
                call("DELETE", "/api/products/%d" % new_id, token=admin_token, expect=204)
            if order_id:
                call("PUT", "/api/orders/%d/status" % order_id, token=admin_token, body={
                    "status": "CONFIRMED", "note": "Xác nhận bởi kiểm thử",
                })
                call("PUT", "/api/orders/%d/status" % order_id, token=admin_token, body={
                    "status": "KHONG_TON_TAI",
                }, expect=400)
                call("PUT", "/api/orders/%d/status" % order_id, token=admin_token, body={
                    "status": "CANCELLED", "note": "Huỷ bởi kiểm thử",
                })
    else:
        print("BỎ QUA nhóm quản trị: chưa đặt DF_ADMIN_PASSWORD")

    # ---------- Nhóm 9: đăng xuất ----------
    call("POST", "/api/auth/logout", token=user_token)
    call("GET", "/api/auth/me", token=user_token, expect=401)

    total = len(RESULTS)
    passed = sum(1 for r in RESULTS if r["ok"])
    print("\nTỔNG: %d/%d yêu cầu đạt kỳ vọng" % (passed, total))
    out_dir = os.path.join(os.path.dirname(__file__), "..", "evidence")
    os.makedirs(out_dir, exist_ok=True)
    with open(os.path.join(out_dir, "api_test_result.json"), "w", encoding="utf-8") as f:
        json.dump({"total": total, "passed": passed, "results": RESULTS}, f, ensure_ascii=False, indent=2)
    return 0 if passed == total else 1


if __name__ == "__main__":
    sys.exit(main())
