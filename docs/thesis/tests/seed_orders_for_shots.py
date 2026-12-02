"""Tạo một ít đơn hàng thử trong ngày trên CSDL phát triển cục bộ.

Mục đích: dashboard "Doanh thu 7 ngày gần nhất" chỉ đọc các đơn trong 7 ngày gần nhất.
Dữ liệu mẫu do DataSeeder sinh nằm rải rác trong quá khứ, nên biểu đồ trống.
Script này đặt vài đơn thật qua API để ảnh chụp giao diện ở Chương 4 có số liệu.

Chỉ chạy với backend cục bộ http://localhost:8080. Không dùng cho môi trường thật.
"""
import json
import random
import urllib.error
import urllib.request

BASE = "http://localhost:8080"
STATUSES = ["CONFIRMED", "SHIPPING", "DELIVERED", "PENDING", "CANCELLED"]


def call(method, path, body=None, token=None):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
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
        return e.code, e.read().decode("utf-8", "replace")


def main():
    import os
    pw = os.getenv("DF_ADMIN_PASSWORD", "")
    if not pw:
        print("Cần đặt DF_ADMIN_PASSWORD để đăng nhập quản trị.")
        return 1
    code, sess = call("POST", "/api/auth/login",
                      {"email": os.getenv("DF_ADMIN_EMAIL", "admin@dryfood.vn"),
                       "password": pw})
    if code != 200:
        print("Đăng nhập thất bại:", code)
        return 1
    token = sess["token"]

    code, data = call("GET", "/api/products?page=0&size=40")
    if code != 200:
        print("Không đọc được danh sách sản phẩm:", code)
        return 1
    items = data["items"] if isinstance(data, dict) else data
    random.seed(20261124)

    created = []
    for i in range(10):
        picks = random.sample(items, 2)
        body = {
            "customerId": (picks[0]["id"] % 300) + 1,
            "note": "Đơn thử nghiệm cho ảnh chụp giao diện",
            "paymentMethod": "COD" if i % 2 == 0 else "TRANSFER",
            "items": [{"productId": p["id"], "quantity": random.randint(1, 3)} for p in picks],
        }
        code, res = call("POST", "/api/orders", body, token=token)
        if code == 201:
            created.append(res)
        else:
            print("  bỏ qua một đơn:", code, str(res)[:120])
    print("Đã tạo %d đơn trong ngày." % len(created))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
