#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
Vẽ sơ đồ Use Case chuẩn UML bằng matplotlib (không cần Graphviz).

Vì sao không dùng PlantUML: layout smetana xếp use case thành một cột dọc và
để đường liên kết cắt nhau, không đạt yêu cầu trình bày trong báo cáo.

Nguyên tắc bố cục của script này:
  - Toàn bộ actor đứng bên trái khung hệ thống.
  - Đường liên kết actor -> use case đi qua một "bus" dọc đặt ngay ngoài khung,
    rồi rẽ ngang vào mép trái ellipse. Nhờ vậy không đường nào cắt qua hình.
  - Use case xếp thành hai cột trên cùng các hàng ngang, nên quan hệ
    «include»/«extend» giữa hai cột là mũi tên ngang thẳng; quan hệ trong cùng
    một cột là mũi tên dọc.

Quy ước UML:
  - «include»: mũi tên từ use case cơ sở trỏ tới use case được bao gồm.
  - «extend» : mũi tên từ use case mở rộng trỏ tới use case cơ sở.

Chạy: python usecase_diagrams.py
Xuất: docs/thesis/diagrams/out/uc_*.png (300 dpi)
"""
import os
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import Ellipse, Rectangle, FancyArrowPatch
from matplotlib.lines import Line2D

plt.rcParams["font.family"] = "Times New Roman"
plt.rcParams["axes.unicode_minus"] = False

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.normpath(os.path.join(HERE, "..", "diagrams", "out"))
os.makedirs(OUT, exist_ok=True)

FOREST = "#1B4437"
UC_FILL = "#EEF6F2"
LINE = "#4A6B5E"
GREY = "#555555"


# --------------------------------------------------------------------------
# Nguyên hàm vẽ
# --------------------------------------------------------------------------
def draw_actor(ax, x, y, label, s=1.0):
    """Actor hình người chuẩn UML; (x, y) là tâm thân."""
    ax.add_patch(plt.Circle((x, y + 0.62 * s), 0.12 * s, fill=False,
                            lw=1.5, color=FOREST, zorder=6))
    ax.add_line(Line2D([x, x], [y + 0.50 * s, y + 0.08 * s],
                       lw=1.5, color=FOREST, zorder=6))
    ax.add_line(Line2D([x - 0.25 * s, x + 0.25 * s],
                       [y + 0.36 * s, y + 0.36 * s],
                       lw=1.5, color=FOREST, zorder=6))
    ax.add_line(Line2D([x, x - 0.20 * s], [y + 0.08 * s, y - 0.28 * s],
                       lw=1.5, color=FOREST, zorder=6))
    ax.add_line(Line2D([x, x + 0.20 * s], [y + 0.08 * s, y - 0.28 * s],
                       lw=1.5, color=FOREST, zorder=6))
    ax.text(x, y - 0.40 * s, label, ha="center", va="top", fontsize=10.5,
            color="#111111", zorder=7, linespacing=1.3)


class Diagram:
    """Khung vẽ + registry use case, tự tính toạ độ neo."""

    def __init__(self, fig_w, fig_h, frame, title):
        self.fig, self.ax = plt.subplots(figsize=(fig_w, fig_h))
        self.ax.set_aspect("equal")
        self.ax.axis("off")
        self.fig.patch.set_facecolor("white")
        self.fig.subplots_adjust(left=0.01, right=0.99, top=0.99, bottom=0.01)
        self.fx, self.fy, self.fw, self.fh = frame
        self.ax.add_patch(Rectangle((self.fx, self.fy), self.fw, self.fh,
                                    facecolor="#FCFDFC", edgecolor=FOREST,
                                    lw=1.7, zorder=0))
        self.ax.text(self.fx + self.fw / 2, self.fy + self.fh - 0.34, title,
                     ha="center", va="center", fontsize=10.8, color=FOREST,
                     fontweight="bold", zorder=3)
        self.uc = {}
        self._spine = None
        self._spine_targets = []

    # -- use case ----------------------------------------------------------
    def P(self, key, label, cx, cy, w=2.30, h=0.58, fs=9.1):
        self.ax.add_patch(Ellipse((cx, cy), w, h, facecolor=UC_FILL,
                                  edgecolor=FOREST, lw=1.2, zorder=4))
        self.ax.text(cx, cy, label, ha="center", va="center", fontsize=fs,
                     color="#111111", zorder=5, linespacing=1.25)
        self.uc[key] = (cx, cy, w, h)

    def L(self, key):
        cx, cy, w, _ = self.uc[key]
        return cx - w / 2, cy

    def Rt(self, key):
        cx, cy, w, _ = self.uc[key]
        return cx + w / 2, cy

    def T(self, key):
        cx, cy, _, h = self.uc[key]
        return cx, cy + h / 2

    def B(self, key):
        cx, cy, _, h = self.uc[key]
        return cx, cy - h / 2

    # -- actor + bus -------------------------------------------------------
    def actor(self, x, y, label):
        draw_actor(self.ax, x, y, label)
        return x + 0.30, y          # mép phải của actor

    def link(self, actor_x, y_actor, keys, spine_x):
        """Nối actor vào một nhóm use case qua bus dọc tại spine_x."""
        self._spine = spine_x
        pts = [self.L(k) for k in keys]
        ys = [p[1] for p in pts] + [y_actor]
        self.ax.add_line(Line2D([spine_x, spine_x], [min(ys), max(ys)],
                                lw=1.0, color=LINE, zorder=2,
                                solid_capstyle="round"))
        self.ax.add_line(Line2D([actor_x, spine_x], [y_actor, y_actor],
                                lw=1.0, color=LINE, zorder=2))
        for (xl, yl) in pts:
            self.ax.add_line(Line2D([spine_x, xl], [yl, yl], lw=1.0,
                                    color=LINE, zorder=2))

    # -- quan hệ -----------------------------------------------------------
    def _arrow(self, p_from, p_to, rad=0.0):
        self.ax.add_patch(FancyArrowPatch(
            p_from, p_to, arrowstyle="-|>", mutation_scale=11, lw=1.0,
            color=GREY, linestyle=(0, (4.5, 2.5)),
            connectionstyle=f"arc3,rad={rad}", shrinkA=3, shrinkB=3,
            zorder=3))

    def _hrel(self, a, b, text, frac=0.5, below=False):
        """Quan hệ ngang a -> b; nhãn đặt tại tham số frac trên đoạn nối,
        lệch vuông góc để không đè lên đường."""
        self._arrow(self.Rt(a), self.L(b))
        x0, y0 = self.Rt(a)
        x1, y1 = self.L(b)
        x = x0 + (x1 - x0) * frac
        y = y0 + (y1 - y0) * frac
        off = -0.16 if below else 0.16
        va = "top" if below else "bottom"
        self.ax.text(x, y + off, text, fontsize=7.8, ha="center", va=va,
                     color=GREY, style="italic", zorder=8,
                     bbox=dict(boxstyle="round,pad=0.10", fc="white",
                               ec="none", alpha=0.92))

    def inc_h(self, a, b, frac=0.5, below=False):
        """«include» ngang: a (cột trái) -> b (cột phải)."""
        self._hrel(a, b, "«include»", frac, below)

    def ext_h(self, a, b, frac=0.5, below=False):
        """«extend» ngang: a (cột trái) -> b (cột phải)."""
        self._hrel(a, b, "«extend»", frac, below)

    def inc_v(self, a, b, dx=0.0):
        """«include» dọc: a (trên) -> b (dưới), cùng cột."""
        self._arrow(self.B(a), self.T(b))
        cx, cy = self.B(a)[0], (self.B(a)[1] + self.T(b)[1]) / 2
        self.ax.text(cx + 0.12 + dx, cy, "«include»", fontsize=7.8,
                     ha="left", va="center", color=GREY, style="italic",
                     zorder=8, bbox=dict(boxstyle="round,pad=0.12", fc="white",
                                         ec="none", alpha=0.95))

    def ext_v(self, a, b, dx=0.0):
        """«extend» dọc: a (dưới) -> b (trên), cùng cột."""
        self._arrow(self.T(a), self.B(b))
        cx, cy = self.T(a)[0], (self.T(a)[1] + self.B(b)[1]) / 2
        self.ax.text(cx + 0.12 + dx, cy, "«extend»", fontsize=7.8,
                     ha="left", va="center", color=GREY, style="italic",
                     zorder=8, bbox=dict(boxstyle="round,pad=0.12", fc="white",
                                         ec="none", alpha=0.95))

    def save(self, name, xlim, ylim):
        self.ax.set_xlim(*xlim)
        self.ax.set_ylim(*ylim)
        path = os.path.join(OUT, name + ".png")
        self.fig.savefig(path, dpi=300, bbox_inches="tight", pad_inches=0.10,
                         facecolor="white")
        plt.close(self.fig)
        print("saved", path)


# ==========================================================================
# UC1 — Sơ đồ use case tổng quát (hai cột, ba actor)
# ==========================================================================
def uc_tong_quat():
    d = Diagram(15.0, 8.4, (2.95, 0.40, 10.35, 8.55),
                "HỆ THỐNG THƯƠNG MẠI ĐIỆN TỬ DRYFOOD")
    cxL, cxR = 4.62, 11.40
    ys = [8.20 - i * 0.82 for i in range(10)]

    L = ["dk", "dn", "dx", "tk", "xt", "gh", "dh", "ls", "hs", "cb"]
    Llab = ["Đăng ký tài khoản", "Đăng nhập", "Đăng xuất",
            "Tìm kiếm sản phẩm", "Xem chi tiết sản phẩm",
            "Quản lý giỏ hàng", "Đặt hàng", "Xem lịch sử đơn hàng",
            "Cập nhật hồ sơ", "Trò chuyện trợ lý ảo"]
    for k, lab, y in zip(L, Llab, ys):
        d.P(k, lab, cxL, y)

    R = ["qldh", "qlsp", "qlkh", "qlvg", "bdc", "pt", "csv"]
    Rlab = ["Quản lý đơn hàng", "Quản lý sản phẩm",
            "Quản lý hồ sơ khách hàng", "Quản lý mã giảm giá",
            "Xem bảng điều khiển", "Phân tích và dự báo AI",
            "Xuất dữ liệu CSV"]
    for k, lab, y in zip(R, Rlab, [8.20 - i * 0.95 for i in range(len(R))]):
        d.P(k, lab, cxR, y, w=2.75)

    a1 = d.actor(1.10, 5.30, "Khách hàng")
    a2 = d.actor(1.10, 1.20, "Khách\n(vãng lai)")
    a3 = d.actor(14.75, 4.45, "Quản trị viên")

    # Hai bus riêng để đường nối của hai actor không trùng nhau
    d.link(a1[0], a1[1], ["dn", "dx", "tk", "xt", "gh", "dh", "ls", "hs", "cb"], 2.68)
    d.link(a2[0], a2[1], ["dk", "dn", "tk", "xt", "cb"], 2.33)

    # Quản trị viên: bus riêng bên phải
    tgt = [d.Rt(k) for k in R]
    SP_R = 13.05
    ysd = [p[1] for p in tgt] + [a3[1]]
    d.ax.add_line(Line2D([SP_R, SP_R], [min(ysd), max(ysd)], lw=1.0,
                         color=LINE, zorder=2, solid_capstyle="round"))
    d.ax.add_line(Line2D([SP_R, a3[0]], [a3[1], a3[1]], lw=1.0, color=LINE,
                         zorder=2))
    for (xr, y) in tgt:
        d.ax.add_line(Line2D([SP_R, xr], [y, y], lw=1.0, color=LINE, zorder=2))

    d.save("uc_01_tong_quat", (0.15, 15.80), (0.30, 9.20))


# ==========================================================================
# UC2 — Phân hệ tài khoản
# ==========================================================================
def uc_tai_khoan():
    d = Diagram(12.4, 7.4, (3.05, 0.45, 8.35, 6.55), "PHÂN HỆ TÀI KHOẢN")
    c1, c2 = 4.75, 9.10

    d.P("cn", "Cập nhật thông tin cá nhân", c1, 6.15, w=2.75)
    d.P("dn", "Đăng nhập",                  c1, 5.20, w=2.20)
    d.P("mk", "Đổi mật khẩu",               c1, 4.25, w=2.30)
    d.P("dk", "Đăng ký tài khoản",          c1, 3.30, w=2.55)
    d.P("dx", "Đăng xuất",                  c1, 2.35, w=2.20)

    d.P("xl", "Kiểm tra phiên\n(xác thực token)", c2, 5.20, w=2.75, h=0.66)
    d.P("px", "Phân quyền theo vai trò",          c2, 4.05, w=2.80)

    a1 = d.actor(1.05, 5.95, "Quản trị viên")
    a2 = d.actor(1.05, 4.15, "Khách hàng")
    a3 = d.actor(1.05, 2.05, "Khách\n(vãng lai)")

    SP = 2.50
    d.link(a1[0], a1[1], ["cn", "dn", "mk", "dx"], SP)
    d.link(a2[0], a2[1], ["cn", "dn", "mk", "dx"], SP)
    d.link(a3[0], a3[1], ["dk", "dn"], SP)

    d.inc_h("dn", "xl")
    d.inc_v("xl", "px")

    d.save("uc_02_tai_khoan", (0.30, 11.75), (0.40, 7.30))


# ==========================================================================
# UC3 - Sản phẩm, giỏ hàng, đặt hàng
# ==========================================================================
def uc_san_pham():
    d = Diagram(13.0, 8.4, (3.05, 0.40, 8.75, 7.55),
                "PHÂN HỆ SẢN PHẨM, GIỎ HÀNG VÀ ĐẶT HÀNG")
    c1, c2 = 4.90, 9.55

    d.P("tk",  "Tìm kiếm sản phẩm",             c1, 7.00, w=2.70)
    d.P("xt",  "Xem chi tiết sản phẩm",         c1, 6.05, w=2.90)
    d.P("gh",  "Thêm vào giỏ hàng",             c1, 5.10, w=2.75)
    d.P("dh",  "Đặt hàng",                      c1, 4.15, w=2.25)
    d.P("ls",  "Xem lịch sử đơn hàng",          c1, 3.20, w=2.90)
    d.P("dg",  "Đánh giá sản phẩm",             c1, 2.25, w=2.70)
    d.P("huy", "Huỷ đơn hàng",                  c1, 1.30, w=2.40)

    d.P("gg", "Áp dụng mã giảm giá",            c2, 4.55, w=2.85)
    d.P("tt", "Chọn phương thức thanh toán",    c2, 3.75, w=3.15)

    a1 = d.actor(1.00, 6.30, "Khách hàng")
    a2 = d.actor(1.00, 1.60, "Khách\n(vãng lai)")

    SP = 2.50
    d.link(a1[0], a1[1], ["tk", "xt", "gh", "dh", "ls", "dg", "huy"], SP)
    d.link(a2[0], a2[1], ["tk", "xt"], SP)

    # «extend»: Thêm vào giỏ hàng mở rộng Xem chi tiết sản phẩm
    d.ext_v("gh", "xt", dx=0.10)
    # «extend»: Đánh giá sản phẩm mở rộng Xem lịch sử đơn hàng
    d.ext_v("dg", "ls", dx=0.10)
    # «include»: Đặt hàng bao gồm Áp dụng mã giảm giá
    d.inc_h("dh", "gg", frac=0.32)
    # «include»: Đặt hàng bao gồm Chọn phương thức thanh toán
    d.inc_h("dh", "tt", frac=0.55, below=True)

    d.save("uc_03_san_pham_giohang", (0.25, 12.40), (0.30, 8.35))


# ==========================================================================
# UC4 - Phân hệ quản trị
# ==========================================================================
def uc_quan_tri():
    d = Diagram(13.0, 9.6, (3.05, 0.10, 8.75, 9.15), "PHÂN HỆ QUẢN TRỊ")
    c1, c2 = 4.90, 9.55

    d.P("dn",  "Đăng nhập",                 c1, 8.40, w=2.25)
    d.P("dh",  "Quản lý đơn hàng",          c1, 6.95, w=2.60)
    d.P("sp",  "Quản lý sản phẩm",          c1, 4.45, w=2.60)
    d.P("kh",  "Quản lý hồ sơ khách hàng",  c1, 3.35, w=3.10)
    d.P("vg",  "Quản lý mã giảm giá",       c1, 2.47, w=2.85)
    d.P("csv", "Xuất dữ liệu CSV",          c1, 1.58, w=2.55)
    d.P("dx",  "Đăng xuất",                 c1, 0.68, w=2.25)

    d.P("duyet", "Duyệt đơn theo trạng thái", c2, 7.37, w=3.15)
    d.P("tim",   "Tìm đơn theo mã đơn",       c2, 6.53, w=2.90)
    d.P("them",  "Thêm, sửa, xoá sản phẩm",   c2, 4.87, w=3.15)
    d.P("kho",   "Cập nhật tồn kho",          c2, 4.03, w=2.75)

    a1 = d.actor(1.00, 4.60, "Quản trị viên")
    d.link(a1[0], a1[1], ["dn", "dh", "sp", "kh", "vg", "csv", "dx"], 2.50)

    d.inc_h("dh", "duyet", frac=0.40)
    d.inc_h("dh", "tim", frac=0.42, below=True)
    d.inc_h("sp", "them", frac=0.40)
    d.inc_h("sp", "kho", frac=0.42, below=True)

    d.save("uc_04_quan_tri", (0.25, 12.40), (-0.10, 9.55))


# ==========================================================================
# UC5 - Thống kê và phân tích AI (ba cột: chức năng - phân tích - kỹ thuật)
# ==========================================================================
def uc_thong_ke():
    d = Diagram(14.2, 8.6, (3.05, 0.40, 10.55, 7.85),
                "PHÂN HỆ THỐNG KÊ VÀ PHÂN TÍCH AI")
    c1, c2 = 4.85, 11.55

    d.P("bdc", "Xem bảng điều khiển",      c1, 7.35, w=2.70)
    d.P("dt",  "Xem doanh thu 7 ngày",     c1, 6.45, w=2.75)
    d.P("top", "Xem sản phẩm bán chạy",    c1, 5.55, w=2.90)
    d.P("tt",  "Xem đơn theo trạng thái",  c1, 4.65, w=2.90)
    d.P("kho", "Cảnh báo tồn kho thấp",    c1, 3.75, w=2.85)
    d.P("pt",  "Chạy phân tích AI",        c1, 2.20, w=2.60)

    d.P("rfm", "Phân nhóm khách hàng RFM", c2, 7.35, w=3.15)
    d.P("du",  "Dự báo doanh thu 30 ngày", c2, 6.15, w=3.10)
    d.P("nh",  "Dự báo nhu cầu sản phẩm",  c2, 4.95, w=3.10)
    d.P("rb",  "Dự đoán nguy cơ rời bỏ",   c2, 3.75, w=3.05)

    a1 = d.actor(1.00, 4.80, "Quản trị viên")
    d.link(a1[0], a1[1], ["bdc", "dt", "top", "tt", "kho", "pt"], 2.50)

    d.inc_h("pt", "rfm", frac=0.50)
    d.inc_h("pt", "du", frac=0.55)
    d.inc_h("pt", "nh", frac=0.62)
    d.inc_h("pt", "rb", frac=0.72)

    d.save("uc_05_thong_ke_ai", (0.25, 14.20), (0.40, 8.50))


# ==========================================================================
# UC6 - Trợ lý ảo
# ==========================================================================
def uc_tro_ly():
    d = Diagram(13.2, 7.2, (3.05, 2.30, 9.75, 5.20), "PHÂN HỆ TRỢ LÝ ẢO")
    c1, c2 = 4.60, 11.05

    d.P("gui", "Gửi câu hỏi",               c1, 4.95, w=2.45)

    d.P("trav", "Tra cứu đơn theo mã",       c2, 7.10, w=3.00)
    d.P("faq",  "Trả lời theo bộ luật FAQ",  c2, 6.15, w=3.20)
    d.P("tim",  "Tìm sản phẩm theo từ khoá", c2, 5.20, w=3.30)
    d.P("llm",  "Gọi mô hình ngôn ngữ lớn",  c2, 4.25, w=3.25)
    d.P("fb",   "Trả lời dự phòng khi lỗi",  c2, 3.30, w=3.20)

    a1 = d.actor(1.00, 4.95, "Khách hàng")
    d.link(a1[0], a1[1], ["gui"], 2.50)

    # «include»: mọi câu hỏi đều đi qua bộ luật FAQ trước
    d.inc_h("gui", "faq", frac=0.30)
    # «extend»: các nhánh phát sinh tuỳ nội dung câu hỏi / cấu hình
    d.ext_h("gui", "trav", frac=0.34)
    d.ext_h("gui", "tim", frac=0.46)
    d.ext_h("gui", "llm", frac=0.62)
    d.ext_h("gui", "fb", frac=0.80)

    d.save("uc_06_tro_ly_ao", (0.25, 12.95), (2.15, 7.60))


if __name__ == "__main__":
    uc_tong_quat()
    uc_tai_khoan()
    uc_san_pham()
    uc_quan_tri()
    uc_thong_ke()
    uc_tro_ly()
    print("DONE ->", OUT)
