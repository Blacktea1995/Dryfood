#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
Vẽ 6 sơ đồ Use Case chuẩn UML bằng matplotlib.

Vì sao không dùng PlantUML: bố cục tự động xếp use case thành một cột dọc và để
đường liên kết cắt qua hình elip, không đạt yêu cầu trình bày của báo cáo in.

VÌ SAO DÙNG ĐƠN VỊ CM:
Figure được khai báo với kích thước vật lý đúng bằng kích thước sẽ in
(16.0 x 10.0 cm), và hệ toạ độ dữ liệu cũng tính bằng cm (xlim 0..16).
Nhờ vậy 1 đơn vị toạ độ = 1 cm trên giấy, và cỡ chữ khai báo bằng point
chính là cỡ chữ thật khi in. Cách làm cũ (figure rộng 15 inch rồi in ở
15.5 cm) làm chữ bị thu nhỏ 2.5 lần, chỉ còn khoảng 3.7 pt — không đọc được.

Quy ước UML:
  «include»: mũi tên từ use case cơ sở trỏ tới use case được bao gồm.
  «extend» : mũi tên từ use case mở rộng trỏ tới use case cơ sở.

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

CM = 1 / 2.54          # cm -> inch
FS_UC = 8.5            # cỡ chữ nhãn use case (pt thật khi in)
FS_ACTOR = 9.0
FS_TITLE = 10.5
FS_REL = 7.5


def draw_actor(ax, x, y, label):
    """Actor hình người chuẩn UML; (x, y) là tâm thân."""
    s = 0.55                                  # bán kính đầu (cm)
    ax.add_patch(plt.Circle((x, y + 1.05 * s), 0.36 * s, fill=False,
                            lw=1.2, color=FOREST, zorder=6))
    ax.add_line(Line2D([x, x], [y + 0.69 * s, y + 0.05 * s],
                       lw=1.2, color=FOREST, zorder=6))
    ax.add_line(Line2D([x - 0.62 * s, x + 0.62 * s],
                       [y + 0.50 * s, y + 0.50 * s],
                       lw=1.2, color=FOREST, zorder=6))
    ax.add_line(Line2D([x, x - 0.52 * s], [y + 0.05 * s, y - 0.62 * s],
                       lw=1.2, color=FOREST, zorder=6))
    ax.add_line(Line2D([x, x + 0.52 * s], [y + 0.05 * s, y - 0.62 * s],
                       lw=1.2, color=FOREST, zorder=6))
    ax.text(x, y - 0.78 * s, label, ha="center", va="top", fontsize=FS_ACTOR,
            color=FOREST, linespacing=1.15, zorder=6)


class Diagram:
    """Khung vẽ một sơ đồ use case trong hệ toạ độ cm."""

    def __init__(self, w_cm, h_cm, frame, title):
        self.w, self.h = w_cm, h_cm
        self.fig = plt.figure(figsize=(w_cm * CM, h_cm * CM))
        self.ax = self.fig.add_axes([0, 0, 1, 1])
        self.ax.set_xlim(0, w_cm)
        self.ax.set_ylim(0, h_cm)
        self.ax.set_aspect("equal")
        self.ax.axis("off")
        self.uc = {}
        self.fx, self.fy, self.fw, self.fh = frame
        self.ax.add_patch(Rectangle((self.fx, self.fy), self.fw, self.fh,
                                    fill=False, lw=1.3, ec=FOREST, zorder=1))
        self.ax.text(self.fx + self.fw / 2, self.fy + self.fh - 0.40, title,
                     ha="center", va="center", fontsize=FS_TITLE,
                     color=FOREST, fontweight="bold", zorder=7)

    # -- use case ---------------------------------------------------------
    def P(self, key, label, cx, cy, w=4.30, h=1.00):
        self.uc[key] = (cx, cy, w, h)
        self.ax.add_patch(Ellipse((cx, cy), w, h, facecolor=UC_FILL,
                                  edgecolor=FOREST, lw=1.1, zorder=4))
        self.ax.text(cx, cy, label, ha="center", va="center",
                     fontsize=FS_UC, color="#14302A", linespacing=1.18,
                     zorder=5)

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

    # -- actor + bus ------------------------------------------------------
    def actor(self, x, y, label):
        draw_actor(self.ax, x, y, label)
        return x + 0.42, y          # mép phải của actor

    def link(self, actor_x, y_actor, keys, spine_x):
        """Nối actor vào một nhóm use case qua bus dọc tại spine_x."""
        pts = [self.L(k) for k in keys]
        ys = [p[1] for p in pts] + [y_actor]
        self.ax.add_line(Line2D([spine_x, spine_x], [min(ys), max(ys)],
                                lw=0.9, color=LINE, zorder=2,
                                solid_capstyle="round"))
        self.ax.add_line(Line2D([actor_x, spine_x], [y_actor, y_actor],
                                lw=0.9, color=LINE, zorder=2))
        for (xl, yl) in pts:
            self.ax.add_line(Line2D([spine_x, xl], [yl, yl], lw=0.9,
                                    color=LINE, zorder=2))

    def link_right(self, actor_x, y_actor, keys, spine_x):
        """Như link() nhưng nối vào mép phải của các use case (actor phải)."""
        pts = [self.Rt(k) for k in keys]
        ys = [p[1] for p in pts] + [y_actor]
        self.ax.add_line(Line2D([spine_x, spine_x], [min(ys), max(ys)],
                                lw=0.9, color=LINE, zorder=2,
                                solid_capstyle="round"))
        self.ax.add_line(Line2D([spine_x, actor_x], [y_actor, y_actor],
                                lw=0.9, color=LINE, zorder=2))
        for (xr, yl) in pts:
            self.ax.add_line(Line2D([spine_x, xr], [yl, yl], lw=0.9,
                                    color=LINE, zorder=2))

    # -- quan hệ ----------------------------------------------------------
    def _arrow(self, p_from, p_to):
        self.ax.add_patch(FancyArrowPatch(
            p_from, p_to, arrowstyle="-|>", mutation_scale=8, lw=0.9,
            color=GREY, linestyle=(0, (3.5, 2.0)), shrinkA=2, shrinkB=2,
            zorder=3))

    def _hrel(self, a, b, text, frac=0.5, below=False):
        """Quan hệ ngang a -> b; nhãn đặt tại tham số frac trên đoạn nối."""
        p0, p1 = self.Rt(a), self.L(b)
        self._arrow(p0, p1)
        x = p0[0] + (p1[0] - p0[0]) * frac
        y = p0[1] + (p1[1] - p0[1]) * frac
        off = -0.26 if below else 0.26
        va = "top" if below else "bottom"
        self.ax.text(x, y + off, text, fontsize=FS_REL, ha="center", va=va,
                     color=GREY, style="italic", zorder=8,
                     bbox=dict(boxstyle="round,pad=0.10", fc="white",
                               ec="none", alpha=0.92))

    def inc_h(self, a, b, frac=0.5, below=False):
        self._hrel(a, b, "«include»", frac, below)

    def ext_h(self, a, b, frac=0.5, below=False):
        self._hrel(a, b, "«extend»", frac, below)

    def _vrel(self, p0, p1, text, cx, cy, dx=0.0):
        self._arrow(p0, p1)
        self.ax.text(cx + dx, cy, text, fontsize=FS_REL, ha="left",
                     va="center", color=GREY, style="italic", zorder=8,
                     bbox=dict(boxstyle="round,pad=0.10", fc="white",
                               ec="none", alpha=0.95))

    def inc_v(self, a, b, dx=0.0):
        """«include» dọc: a (trên) -> b (dưới), cùng cột."""
        p0, p1 = self.B(a), self.T(b)
        self._vrel(p0, p1, "«include»", p0[0] + 0.15 + dx,
                   (p0[1] + p1[1]) / 2)

    def ext_v(self, a, b, dx=0.0):
        """«extend» dọc: a (dưới) -> b (trên), cùng cột."""
        p0, p1 = self.T(a), self.B(b)
        self._vrel(p0, p1, "«extend»", p0[0] + 0.15 + dx,
                   (p0[1] + p1[1]) / 2)

    def rel_bus(self, a, b, bus_x, text, label_dx=0.0, label_side="above"):
        """Quan hệ a -> b định tuyến vuông góc qua một bus dọc tại bus_x.

        Dùng khi nhiều quan hệ cùng xuất phát từ một use case: các đoạn ngang
        không cắt qua hình elip và nhãn được đặt trong khoảng trống giữa hai
        cột nên không chồng lên nhau.
        """
        x0, y0 = self.Rt(a)
        x1, y1 = self.L(b)
        self.ax.add_line(Line2D([x0, bus_x], [y0, y0], lw=0.9, color=GREY,
                                linestyle=(0, (3.5, 2.0)), zorder=3))
        self.ax.add_line(Line2D([bus_x, x1], [y1, y1], lw=0.9, color=GREY,
                                linestyle=(0, (3.5, 2.0)), zorder=3))
        self.ax.add_patch(FancyArrowPatch(
            (x1 - 0.02, y1), (x1, y1), arrowstyle="-|>", mutation_scale=8,
            lw=0.9, color=GREY, linestyle="solid", shrinkA=0, shrinkB=0,
            zorder=4))
        dy = 0.24 if label_side == "above" else -0.24
        va = "bottom" if label_side == "above" else "top"
        self.ax.text((bus_x + x1) / 2 + label_dx, y1 + dy, text,
                     fontsize=FS_REL, ha="center", va=va, color=GREY,
                     style="italic", zorder=8,
                     bbox=dict(boxstyle="round,pad=0.08", fc="white",
                               ec="none", alpha=0.95))

    def bus_line(self, y_from, y_to, bus_x):
        """Vẽ đoạn bus dọc dùng chung cho nhiều quan hệ."""
        self.ax.add_line(Line2D([bus_x, bus_x], [y_from, y_to], lw=0.9,
                                color=GREY, linestyle=(0, (3.5, 2.0)), zorder=3))

    def save(self, name):
        path = os.path.join(OUT, name + ".png")
        self.fig.savefig(path, dpi=300, facecolor="white",
                         bbox_inches="tight", pad_inches=0.06)
        plt.close(self.fig)
        print("saved", path)




# ==========================================================================
# UC1 — Sơ đồ use case tổng quát (hai cột, ba tác nhân)
# ==========================================================================
def uc_tong_quat():
    W, H = 15.5, 12.6
    d = Diagram(W, H, (3.85, 0.30, 9.30, 11.95),
                "HỆ THỐNG THƯƠNG MẠI ĐIỆN TỬ DRYFOOD")
    cL, cR = 6.05, 10.35

    left = [
        ("dk", "Đăng ký tài khoản"),
        ("dn", "Đăng nhập"),
        ("dx", "Đăng xuất"),
        ("tk", "Tìm kiếm sản phẩm"),
        ("xt", "Xem chi tiết sản phẩm"),
        ("gh", "Quản lý giỏ hàng"),
        ("dh", "Đặt hàng"),
        ("ls", "Xem lịch sử đơn hàng"),
        ("hs", "Cập nhật hồ sơ"),
        ("cb", "Trò chuyện trợ lý ảo"),
    ]
    for i, (k, lab) in enumerate(left):
        d.P(k, lab, cL, 10.45 - i * 1.04, w=3.75, h=0.84)

    right = [
        ("qldh", "Quản lý đơn hàng"),
        ("qlsp", "Quản lý sản phẩm"),
        ("qlkh", "Quản lý hồ sơ\nkhách hàng"),
        ("qlvg", "Quản lý mã giảm giá"),
        ("bdc",  "Xem bảng điều khiển"),
        ("pt",   "Phân tích, dự báo"),
        ("csv",  "Xuất dữ liệu CSV"),
    ]
    for i, (k, lab) in enumerate(right):
        d.P(k, lab, cR, 10.45 - i * 1.56, w=3.55, h=0.88)

    a1 = d.actor(1.55, 7.55, "Khách hàng")
    a2 = d.actor(1.55, 1.90, "Khách\n(vãng lai)")
    a3 = d.actor(14.45, 6.05, "Quản trị viên")

    d.link(a1[0], a1[1], ["dn", "dx", "tk", "xt", "gh", "dh", "ls", "hs", "cb"], 3.50)
    d.link(a2[0], a2[1], ["dk", "dn", "tk", "xt", "cb"], 3.05)
    d.link_right(a3[0], a3[1],
                 ["qldh", "qlsp", "qlkh", "qlvg", "bdc", "pt", "csv"], 13.55)

    d.save("uc_01_tong_quat")


# ==========================================================================
# UC2 — Phân hệ tài khoản
# ==========================================================================
def uc_tai_khoan():
    W, H = 15.5, 9.4
    d = Diagram(W, H, (3.85, 0.30, 9.30, 8.75), "PHÂN HỆ TÀI KHOẢN")
    c1, c2 = 6.05, 10.90

    d.P("cn", "Cập nhật thông tin cá nhân", c1, 7.30, w=4.05)
    d.P("dn", "Đăng nhập", c1, 6.10, w=3.45)
    d.P("mk", "Đổi mật khẩu", c1, 4.90, w=3.60)
    d.P("dk", "Đăng ký tài khoản", c1, 3.70, w=3.85)
    d.P("dx", "Đăng xuất", c1, 2.50, w=3.45)

    d.P("xl", "Kiểm tra phiên đăng nhập", c2, 6.10, w=4.15)
    d.P("px", "Phân quyền theo vai trò", c2, 4.55, w=4.20)

    a1 = d.actor(1.55, 6.80, "Quản trị viên")
    a2 = d.actor(1.55, 4.60, "Khách hàng")
    a3 = d.actor(1.55, 2.30, "Khách\n(vãng lai)")

    d.link(a1[0], a1[1], ["cn", "dn", "mk", "dx"], 3.05)
    d.link(a2[0], a2[1], ["cn", "dn", "mk", "dx"], 3.35)
    d.link(a3[0], a3[1], ["dk", "dn"], 3.62)

    d.inc_h("dn", "xl", frac=0.55)
    d.inc_v("xl", "px")

    d.save("uc_02_tai_khoan")


# ==========================================================================
# UC3 — Sản phẩm, giỏ hàng, đặt hàng
# ==========================================================================
def uc_san_pham():
    W, H = 15.5, 12.0
    d = Diagram(W, H, (3.80, 0.30, 11.05, 11.35),
                "PHÂN HỆ SẢN PHẨM, GIỎ HÀNG VÀ ĐẶT HÀNG")
    c1, c2 = 5.95, 11.45

    ys = [9.55, 8.20, 6.85, 5.50, 4.15, 2.80, 1.45]
    d.P("tk",  "Tìm kiếm sản phẩm",       c1, ys[0], w=3.75, h=0.80)
    d.P("xt",  "Xem chi tiết sản phẩm",   c1, ys[1], w=3.90, h=0.80)
    d.P("gh",  "Thêm vào giỏ hàng",       c1, ys[2], w=3.75, h=0.80)
    d.P("dh",  "Đặt hàng",                c1, ys[3], w=3.20, h=0.80)
    d.P("ls",  "Xem lịch sử đơn hàng",    c1, ys[4], w=3.80, h=0.80)
    d.P("dg",  "Đánh giá sản phẩm",       c1, ys[5], w=3.70, h=0.80)
    d.P("huy", "Huỷ đơn hàng",            c1, ys[6], w=3.40, h=0.80)

    d.P("gg", "Áp dụng mã giảm giá", c2, ys[3], w=3.95, h=0.85)
    d.P("tt", "Chọn phương thức\nthanh toán", c2, ys[4], w=3.95, h=1.05)

    a1 = d.actor(1.50, 8.10, "Khách hàng")
    a2 = d.actor(1.50, 2.20, "Khách\n(vãng lai)")

    d.link(a1[0], a1[1], ["tk", "xt", "gh", "dh", "ls", "dg", "huy"], 3.00)
    d.link(a2[0], a2[1], ["tk", "xt"], 3.42)

    # «extend» dọc: nhãn đặt ngoài cột ellipse để không đè lên viền
    d.ext_v("gh", "xt", dx=0.30)
    d.ext_v("dg", "ls", dx=0.30)

    # «include» định tuyến qua bus dọc trong khoảng trống giữa hai cột
    BX = 8.60
    d.bus_line(ys[4], ys[3], BX)
    d.rel_bus("dh", "gg", BX, "«include»")
    d.rel_bus("dh", "tt", BX, "«include»", label_side="below")

    d.save("uc_03_san_pham_giohang")


# ==========================================================================
# UC4 — Phân hệ quản trị
# ==========================================================================
def uc_quan_tri():
    W, H = 15.5, 11.4
    d = Diagram(W, H, (3.85, 0.30, 9.30, 10.75), "PHÂN HỆ QUẢN TRỊ")
    c1, c2 = 6.05, 10.90

    d.P("dn",  "Đăng nhập", c1, 9.60, w=3.40)
    d.P("dh",  "Quản lý đơn hàng", c1, 8.20, w=3.85)
    d.P("sp",  "Quản lý sản phẩm", c1, 5.60, w=3.85)
    d.P("kh",  "Quản lý hồ sơ\nkhách hàng", c1, 4.20, w=3.90, h=1.05)
    d.P("vg",  "Quản lý mã giảm giá", c1, 2.85, w=4.00)
    d.P("csv", "Xuất dữ liệu CSV", c1, 1.65, w=3.80)

    d.P("duyet", "Duyệt đơn theo trạng thái", c2, 8.70, w=4.25)
    d.P("tim",   "Tìm đơn theo mã đơn", c2, 7.35, w=4.05)
    d.P("them",  "Thêm, sửa, xoá sản phẩm", c2, 5.60, w=4.25)
    d.P("kho",   "Cập nhật tồn kho", c2, 4.25, w=3.95)

    a1 = d.actor(1.55, 5.60, "Quản trị viên")
    d.link(a1[0], a1[1], ["dn", "dh", "sp", "kh", "vg", "csv"], 3.05)

    d.inc_h("dh", "duyet", frac=0.44)
    d.inc_h("dh", "tim", frac=0.44, below=True)
    d.inc_h("sp", "them", frac=0.44)
    d.inc_h("sp", "kho", frac=0.44, below=True)

    d.save("uc_04_quan_tri")


# ==========================================================================
# UC5 — Thống kê và phân tích
# ==========================================================================
def uc_thong_ke():
    W, H = 15.5, 10.8
    d = Diagram(W, H, (3.80, 0.30, 11.40, 10.15),
                "PHÂN HỆ THỐNG KÊ VÀ PHÂN TÍCH AI")
    c1, c2 = 5.80, 11.60

    d.P("bdc", "Xem bảng điều khiển", c1, 8.90, w=3.65)
    d.P("dt",  "Xem doanh thu 7 ngày", c1, 7.80, w=3.70)
    d.P("top", "Xem sản phẩm bán chạy", c1, 6.70, w=3.80)
    d.P("tt",  "Xem đơn theo trạng thái", c1, 5.60, w=3.80)
    d.P("kho", "Cảnh báo tồn kho thấp", c1, 4.50, w=3.75)
    d.P("pt",  "Chạy phân tích", c1, 2.30, w=3.35)

    d.P("rfm", "Phân nhóm khách hàng RFM", c2, 8.90, w=4.00)
    d.P("du",  "Dự báo doanh thu 30 ngày", c2, 7.55, w=4.00)
    d.P("nh",  "Dự báo nhu cầu sản phẩm", c2, 6.20, w=4.00)
    d.P("rb",  "Dự đoán nguy cơ rời bỏ", c2, 4.85, w=3.95)

    a1 = d.actor(1.50, 5.60, "Quản trị viên")
    d.link(a1[0], a1[1], ["bdc", "dt", "top", "tt", "kho", "pt"], 3.00)

    BX = 8.35
    d.bus_line(d.uc["pt"][1], 8.90, BX)
    for k in ("rfm", "du", "nh", "rb"):
        d.rel_bus("pt", k, BX, "«include»")

    d.save("uc_05_thong_ke_ai")


# ==========================================================================
# UC6 — Trợ lý ảo
# ==========================================================================
def uc_tro_ly():
    W, H = 15.5, 9.6
    d = Diagram(W, H, (3.80, 0.30, 11.40, 8.95), "PHÂN HỆ TRỢ LÝ ẢO")
    c1, c2 = 5.70, 11.55

    d.P("gui", "Gửi câu hỏi", c1, 4.60, w=3.30)

    d.P("trav", "Tra cứu đơn theo mã",       c2, 7.95, w=4.05)
    d.P("faq",  "Trả lời theo bộ luật FAQ",  c2, 6.65, w=4.10)
    d.P("tim",  "Tìm sản phẩm theo từ khoá", c2, 5.35, w=4.15)
    d.P("llm",  "Gọi mô hình ngôn ngữ lớn",  c2, 4.05, w=4.10)
    d.P("fb",   "Trả lời dự phòng khi lỗi",  c2, 2.75, w=4.05)

    a1 = d.actor(1.50, 4.60, "Khách hàng")
    d.link(a1[0], a1[1], ["gui"], 3.00)

    BX = 8.30
    d.bus_line(2.75, 7.95, BX)
    d.rel_bus("gui", "faq",  BX, "«include»")
    d.rel_bus("gui", "trav", BX, "«extend»")
    d.rel_bus("gui", "tim",  BX, "«extend»")
    d.rel_bus("gui", "llm",  BX, "«extend»")
    d.rel_bus("gui", "fb",   BX, "«extend»")

    d.save("uc_06_tro_ly_ao")


if __name__ == "__main__":
    uc_tong_quat()
    uc_tai_khoan()
    uc_san_pham()
    uc_quan_tri()
    uc_thong_ke()
    uc_tro_ly()
    print("DONE ->", OUT)
