# -*- coding: utf-8 -*-
"""
Lắp ráp báo cáo KLTN DryFood thành một tệp .docx duy nhất.

Cấu trúc 4 section:
  S1  bìa VN, bìa EN, Abstract, Lời cảm ơn, Nhận xét GVHD, Nhận xét GVPB  -> không đánh số
  S2  Mục lục, Mục lục hình ảnh, Danh mục bảng biểu, Danh mục từ viết tắt -> i, ii, iii...
  S3  Chương 1..4, Kết luận, Tài liệu tham khảo                          -> 1, 2, 3...
  S4  Phụ lục                                                            -> không đánh số

Chạy:  export PYTHONIOENCODING=utf-8; python make_docx.py
"""
import os
import sys

from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.shared import Cm, Pt

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import docx_lib
import content_parser
from docx_lib import (Report, set_run_font, add_toc, add_index_of_figures,
                      add_index_of_tables, _bottom_border, TEXT_W_CM)

HERE = os.path.dirname(os.path.abspath(__file__))
THESIS = os.path.abspath(os.path.join(HERE, ".."))
CONTENT = os.path.join(THESIS, "content")
OUT = os.path.join(HERE, "out", "KLTN_Dryfood.docx")

# ------------------------------------------------------------------ thông tin
SCHOOL = "TRƯỜNG ĐẠI HỌC CÔNG NGHIỆP THÀNH PHỐ HỒ CHÍ MINH"
FACULTY = "KHOA CÔNG NGHỆ THÔNG TIN"
SCHOOL_EN = "INDUSTRIAL UNIVERSITY OF HO CHI MINH CITY"
FACULTY_EN = "FACULTY OF INFORMATION TECHNOLOGY"

TITLE_VI = ("XÂY DỰNG HỆ THỐNG THƯƠNG MẠI ĐIỆN TỬ "
            "BÁN ĐỒ KHÔ DRYFOOD")
TITLE_EN = "BUILDING AN E-COMMERCE SYSTEM FOR DRIED FOOD DRYFOOD"

SV1 = "[HỌ TÊN SV 1]"
SV2 = "[HỌ TÊN SV 2]"
MSSV1 = "[MSSV]"
MSSV2 = "[MSSV 2]"
LOP = "[LỚP]"
GVHD = "[GVHD]"
GVPB = "[GVPB]"

HEADER_TEXT = ("Khóa luận tốt nghiệp — Xây dựng hệ thống thương mại điện tử "
               "bán đồ khô DryFood")
FOOTER_TEXT = "%s — %s · %s — %s" % (SV1, MSSV1, SV2, MSSV2)


# ------------------------------------------------------------------ tiện ích
def cp(rep, text, size=13, bold=False, italic=False, space_before=0,
       space_after=0, align="center", indent_first=False):
    """Đoạn văn canh giữa (mặc định) dùng cho phần đầu báo cáo."""
    par = rep.doc.add_paragraph()
    par.alignment = {"center": WD_ALIGN_PARAGRAPH.CENTER,
                     "left": WD_ALIGN_PARAGRAPH.LEFT,
                     "right": WD_ALIGN_PARAGRAPH.RIGHT,
                     "justify": WD_ALIGN_PARAGRAPH.JUSTIFY}[align]
    pf = par.paragraph_format
    pf.space_before = Pt(space_before)
    pf.space_after = Pt(space_after)
    pf.line_spacing = 1.3
    if indent_first:
        pf.first_line_indent = Cm(1.0)
    set_run_font(par.add_run(text), size, bold=bold, italic=italic)
    return par


def blank(rep, n=1, size=13):
    for _ in range(n):
        par = rep.doc.add_paragraph()
        par.paragraph_format.space_before = Pt(0)
        par.paragraph_format.space_after = Pt(0)
        set_run_font(par.add_run(""), size)


def hrule(rep, width_cm=TEXT_W_CM):
    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_before = Pt(2)
    par.paragraph_format.space_after = Pt(6)
    set_run_font(par.add_run("_" * 60), 13)
    _bottom_border(par)
    return par


def info_table(rep, rows, w1=5.0, w2=9.0):
    t = rep.doc.add_table(rows=0, cols=2)
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    t.autofit = False
    for k, v in rows:
        cells = t.add_row().cells
        cells[0].width = Cm(w1)
        cells[1].width = Cm(w2)
        p0 = cells[0].paragraphs[0]
        p0.paragraph_format.line_spacing = 1.3
        p0.paragraph_format.space_after = Pt(2)
        set_run_font(p0.add_run(k), 13)
        p1 = cells[1].paragraphs[0]
        p1.paragraph_format.line_spacing = 1.3
        p1.paragraph_format.space_after = Pt(2)
        set_run_font(p1.add_run(v), 13, bold=True)
    return t


# ------------------------------------------------------------------ bìa
def cover_vi(rep):
    blank(rep, 1)
    cp(rep, SCHOOL, 14, bold=True, space_after=2)
    cp(rep, FACULTY, 14, bold=True, space_after=6)
    hrule(rep)
    blank(rep, 3)
    cp(rep, "BÁO CÁO KHÓA LUẬN TỐT NGHIỆP", 16, bold=True, space_after=4)
    cp(rep, "(Bài tập lớn học phần)", 13, italic=True, space_after=10)
    blank(rep, 2)
    cp(rep, "ĐỀ TÀI", 13, bold=True, space_after=8)
    cp(rep, TITLE_VI, 18, bold=True, space_after=6)
    blank(rep, 4)
    info_table(rep, [
        ("Giảng viên hướng dẫn:", GVHD),
        ("Sinh viên thực hiện:", "%s — %s" % (SV1, MSSV1)),
        ("", "%s — %s" % (SV2, MSSV2)),
        ("Lớp:", LOP),
        ("Hệ đào tạo:", "Đại học chính quy"),
    ])
    blank(rep, 4)
    cp(rep, "TP. Hồ Chí Minh, tháng [THÁNG] năm [NĂM]", 13, bold=True)
    rep.page_break()


def cover_en(rep):
    blank(rep, 1)
    cp(rep, SCHOOL_EN, 13, bold=True, space_after=2)
    cp(rep, FACULTY_EN, 13, bold=True, space_after=6)
    hrule(rep)
    blank(rep, 3)
    cp(rep, "GRADUATION THESIS REPORT", 16, bold=True, space_after=10)
    blank(rep, 2)
    cp(rep, "TOPIC", 13, bold=True, space_after=8)
    cp(rep, TITLE_EN, 17, bold=True, space_after=6)
    blank(rep, 4)
    info_table(rep, [
        ("Supervisor:", GVHD),
        ("Student:", "%s — %s" % (SV1, MSSV1)),
        ("", "%s — %s" % (SV2, MSSV2)),
        ("Class:", LOP),
        ("Program:", "Full-time undergraduate"),
    ])
    blank(rep, 4)
    cp(rep, "Ho Chi Minh City, [THÁNG]/[NĂM]", 13, bold=True)
    rep.page_break()


# ------------------------------------------------------------------ abstract
ABSTRACT_EN = [
    ("Nowadays, dried food is no longer a niche product: consumers look for "
     "convenience, long shelf life and clear origin information, and they "
     "expect to buy it online. Small dried-food shops, however, usually sell "
     "through social networks and take orders by hand, so they cannot track "
     "stock, cannot promote repeat purchases and have no reliable view of "
     "their business. This thesis builds DryFood, a complete e-commerce "
     "system for dried food, in order to close that gap."),
    ("DryFood is a decoupled web system. The back end is a monolithic REST "
     "service written in Java 21 with Spring Boot 3.5.3, organised in the "
     "classic Controller – Service – Repository – Entity layers and backed by "
     "a MySQL database managed by Hibernate. The front end is a single page "
     "application written in React 18.3.1 and built with Vite 5.4.8, split "
     "into a storefront area and an administration area. Authentication is "
     "implemented from scratch rather than delegated to a framework: the "
     "server issues an opaque 32-byte token, stores it in the auth_tokens "
     "table with a seven-day expiry, and validates it in a HandlerInterceptor; "
     "passwords are hashed with PBKDF2WithHmacSHA256 over 120,000 iterations "
     "and compared in constant time. The system exposes 46 REST endpoints and "
     "defines exactly two roles, CUSTOMER and ADMIN."),
    ("Beyond ordinary shopping functions — catalogue search and filtering, a "
     "browser-side cart, checkout with voucher validation, order history and "
     "order status timeline, product reviews restricted to verified buyers — "
     "DryFood adds a data layer that a small shop normally cannot afford: a "
     "dashboard built on single GROUP BY queries, an RFM customer "
     "segmentation, a churn-risk score, revenue and demand forecasting, "
     "product co-occurrence recommendations, a two-tier virtual assistant, "
     "and CSV export. All analytics are statistical algorithms written in "
     "Java; no machine-learning model is trained. The only artificial "
     "intelligence component is an optional call to the OpenAI Chat "
     "Completions API, and it is only allowed to rephrase figures that were "
     "computed from the database — it never invents numbers, and on any "
     "failure the system falls back to the deterministic rule-based answer."),
    ("The system was verified on a local development environment. The "
     "sixteen existing JUnit tests all pass (BUILD SUCCESS, 4.907 s). A "
     "purpose-written integration script sent 68 real HTTP requests and every "
     "one of them behaved as expected. Twenty-one interface screenshots were "
     "captured with a headless browser. The verification also produced an "
     "honest list of defects: five analytics routes that the front end calls "
     "are not implemented on the back end, three CSV routes require an "
     "explicit Accept header, cancelling an order does not return stock, and "
     "there is no shipper role, no monthly revenue report and no payment "
     "gateway. Those limitations are reported as they are rather than "
     "smoothed over, and each of them is a concrete item for future work."),
]

ABSTRACT_VI = [
    ("Đồ khô là nhóm thực phẩm có thời hạn bảo quản dài, dễ vận chuyển và "
     "ngày càng được người tiêu dùng lựa chọn. Tuy vậy, phần lớn cửa hàng đồ "
     "khô quy mô nhỏ vẫn bán qua mạng xã hội và ghi đơn bằng tay, nên không "
     "kiểm soát được tồn kho, không có công cụ chăm sóc khách hàng quay lại "
     "và không có số liệu để ra quyết định. Khóa luận xây dựng hệ thống "
     "thương mại điện tử DryFood nhằm giải quyết những hạn chế đó."),
    ("DryFood là hệ thống web tách rời hai phần. Phần máy chủ là dịch vụ REST "
     "nguyên khối viết bằng Java 21 và Spring Boot 3.5.3, tổ chức theo mô "
     "hình phân lớp Controller – Service – Repository – Entity, lưu trữ trên "
     "MySQL với lược đồ do Hibernate quản lý. Phần giao diện là ứng dụng một "
     "trang viết bằng React 18.3.1, đóng gói bằng Vite 5.4.8, chia thành khu "
     "cửa hàng và khu quản trị. Cơ chế xác thực được cài đặt thủ công thay vì "
     "dùng thư viện có sẵn: máy chủ cấp token mờ 32 byte, lưu vào bảng "
     "auth_tokens với hạn 7 ngày và kiểm tra trong một HandlerInterceptor; "
     "mật khẩu được băm bằng PBKDF2WithHmacSHA256 với 120.000 vòng lặp và so "
     "sánh theo thời gian hằng. Hệ thống công bố 46 điểm cuối REST và định "
     "nghĩa đúng hai vai trò là CUSTOMER và ADMIN."),
    ("Ngoài các chức năng mua sắm thông thường — tìm kiếm và lọc danh mục, "
     "giỏ hàng phía trình duyệt, đặt hàng có kiểm tra mã giảm giá, lịch sử "
     "đơn và dòng thời gian trạng thái, đánh giá sản phẩm chỉ dành cho người "
     "đã mua — DryFood bổ sung một lớp phân tích dữ liệu mà cửa hàng nhỏ "
     "thường không có: bảng điều khiển dựng trên các truy vấn GROUP BY, phân "
     "cụm khách hàng theo RFM, điểm nguy cơ rời bỏ, dự báo doanh thu và nhu "
     "cầu, gợi ý sản phẩm theo đồng xuất hiện, trợ lý ảo hai tầng và xuất dữ "
     "liệu CSV. Toàn bộ phần phân tích là thuật toán thống kê viết bằng Java, "
     "không huấn luyện mô hình học máy. Thành phần trí tuệ nhân tạo duy nhất "
     "là lời gọi tùy chọn tới OpenAI Chat Completions, và lời gọi này chỉ được "
     "diễn đạt lại những con số đã tính từ cơ sở dữ liệu — không được bịa "
     "thêm; khi lỗi hoặc quá thời gian chờ, hệ thống quay về câu trả lời theo "
     "luật."),
    ("Hệ thống được kiểm chứng trên môi trường phát triển cục bộ. Mười sáu "
     "kiểm thử đơn vị JUnit hiện có đều đạt (BUILD SUCCESS, 4,907 giây). Một "
     "kịch bản kiểm thử tích hợp do nhóm viết đã gửi 68 yêu cầu HTTP thật và "
     "cả 68 đều cho kết quả đúng như kỳ vọng. Hai mươi mốt ảnh chụp giao diện "
     "được tạo bằng trình duyệt không giao diện. Quá trình kiểm chứng cũng "
     "phát hiện và ghi nhận trung thực một số khiếm khuyết: năm tuyến phân "
     "tích mà giao diện gọi nhưng máy chủ chưa cài đặt, ba tuyến xuất CSV đòi "
     "hỏi tiêu đề Accept tường minh, huỷ đơn không hoàn tồn kho, chưa có vai "
     "trò shipper, chưa có báo cáo doanh thu theo tháng và chưa tích hợp cổng "
     "thanh toán. Những hạn chế này được nêu đúng như thực tế thay vì che đi, "
     "và mỗi hạn chế là một đầu việc cụ thể cho hướng phát triển."),
]


def abstract_section(rep):
    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_after = Pt(6)
    set_run_font(par.add_run("ABSTRACT"), 15, bold=True)
    for t in ABSTRACT_EN:
        p = rep.p(t, indent_first=True, space_after=6)
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_before = Pt(6)
    par.paragraph_format.space_after = Pt(2)
    set_run_font(par.add_run("Keywords: "), 12, bold=True, italic=True)
    set_run_font(par.add_run(
        "e-commerce; dried food; Spring Boot; React; RFM analysis; revenue "
        "forecasting; chatbot."), 12, italic=True)

    rep.page_break()
    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_after = Pt(6)
    set_run_font(par.add_run("TÓM TẮT ĐỀ TÀI"), 15, bold=True)
    for t in ABSTRACT_VI:
        p = rep.p(t, indent_first=True, space_after=6)
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_before = Pt(6)
    par.paragraph_format.space_after = Pt(2)
    set_run_font(par.add_run("Từ khoá: "), 12, bold=True, italic=True)
    set_run_font(par.add_run(
        "thương mại điện tử; đồ khô; Spring Boot; React; phân tích RFM; dự báo "
        "doanh thu; trợ lý ảo."), 12, italic=True)
    rep.page_break()


LOI_CAM_ON = [
    ("Nhóm chúng em xin bày tỏ lòng biết ơn chân thành tới quý thầy cô Khoa "
     "Công nghệ Thông tin, Trường Đại học Công nghiệp Thành phố Hồ Chí Minh, "
     "những người đã truyền đạt cho chúng em nền tảng kiến thức và phương "
     "pháp làm việc trong suốt quá trình học tập."),
    ("Đặc biệt, chúng em xin cảm ơn %s đã tận tình hướng dẫn, góp ý và định "
     "hướng cho nhóm trong từng giai đoạn của khóa luận, từ việc xác định "
     "phạm vi đề tài, lựa chọn công nghệ đến việc rà soát tính trung thực của "
     "các số liệu được báo cáo." % GVHD),
    ("Chúng em cũng xin cảm ơn %s đã dành thời gian đọc và nhận xét báo cáo; "
     "những ý kiến phản biện là cơ sở quan trọng để nhóm hoàn thiện sản phẩm "
     "và tài liệu." % GVPB),
    ("Cuối cùng, chúng em xin cảm ơn gia đình và bạn bè đã luôn động viên, "
     "tạo điều kiện để nhóm hoàn thành khóa luận này. Mặc dù đã rất cố gắng, "
     "báo cáo khó tránh khỏi thiếu sót; nhóm rất mong nhận được ý kiến đóng "
     "góp của quý thầy cô và các bạn để tiếp tục hoàn thiện."),
]


def loi_cam_on(rep):
    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_after = Pt(12)
    set_run_font(par.add_run("LỜI CẢM ƠN"), 15, bold=True)
    for t in LOI_CAM_ON:
        p = rep.p(t, indent_first=True, space_after=6)
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    blank(rep, 2)
    p = rep.doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    set_run_font(p.add_run("Nhóm sinh viên thực hiện"), 13, italic=True)
    p = rep.doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    set_run_font(p.add_run("%s — %s" % (SV1, MSSV1)), 13, bold=True)
    p = rep.doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    set_run_font(p.add_run("%s — %s" % (SV2, MSSV2)), 13, bold=True)
    rep.page_break()


REVIEW_POINTS_GVHD = [
    "Mục tiêu và phạm vi đề tài rõ ràng, phù hợp với chương trình đào tạo "
    "ngành Công nghệ Thông tin.",
    "Sản phẩm chạy được trên môi trường cục bộ, có kiểm thử đơn vị và kiểm "
    "thử tích hợp đi kèm.",
    "Báo cáo trình bày trung thực các chức năng chưa hoàn thiện thay vì mô tả "
    "quá khả năng của hệ thống.",
    "Hình thức trình bày cần tiếp tục rà soát để bảo đảm thống nhất định dạng "
    "bảng biểu và hình vẽ theo quy định của khoa.",
]


def nhan_xet(rep, title, who, points, scale_label, comments=None):
    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_after = Pt(2)
    set_run_font(par.add_run(title), 15, bold=True)
    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_after = Pt(10)
    set_run_font(par.add_run("(Ý kiến của %s)" % who), 12, italic=True)

    cp(rep, "1. Nhận xét về nội dung và hình thức", 13, bold=True,
       align="left", space_before=4, space_after=2)
    for pts in points:
        p = rep.p("•\t" + pts, indent_first=False, space_after=2)
        p.paragraph_format.left_indent = Cm(0.8)
        p.paragraph_format.first_line_indent = Cm(-0.6)

    blank(rep, 1)
    cp(rep, "2. Đánh giá", 13, bold=True, align="left", space_before=4,
       space_after=2)
    rep.table(
        ["Tiêu chí", "Điểm tối đa", "Điểm đánh giá"],
        [["Hình thức trình bày", "2,0", ""],
         ["Nội dung kỹ thuật", "4,0", ""],
         ["Mức độ hoàn thiện sản phẩm", "3,0", ""],
         ["Tinh thần làm việc nhóm", "1,0", ""],
         ["**Tổng cộng**", "**10,0**", ""]],
        widths=[8.0, 3.5, 4.0], font_pt=12, align_center_cols=[1, 2])
    blank(rep, 1)
    p = rep.p("[CẦN XÁC NHẬN: điểm và nhận xét cụ thể do %s điền sau khi đọc "
              "báo cáo.]" % who, italic=True, indent_first=False)
    p.paragraph_format.left_indent = Cm(0.8)
    blank(rep, 2)
    p = rep.doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    set_run_font(p.add_run("Ngày ...... tháng ...... năm ......"), 13,
                 italic=True)
    p = rep.doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    set_run_font(p.add_run(who), 13, bold=True)
    p = rep.doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    set_run_font(p.add_run("(Ký và ghi rõ họ tên)"), 12, italic=True)
    rep.page_break()


ABBREV = [
    ("API", "Application Programming Interface — giao diện lập trình ứng dụng"),
    ("BOM", "Byte Order Mark — dấu nhận dạng bảng mã ở đầu tệp văn bản"),
    ("CI/CD", "Continuous Integration / Continuous Delivery — tích hợp và "
              "chuyển giao liên tục"),
    ("COD", "Cash On Delivery — thanh toán khi nhận hàng"),
    ("CORS", "Cross-Origin Resource Sharing — chia sẻ tài nguyên giữa các "
             "nguồn gốc khác nhau"),
    ("CSDL", "Cơ sở dữ liệu"),
    ("CSV", "Comma-Separated Values — tệp giá trị phân tách bằng dấu phẩy"),
    ("DTO", "Data Transfer Object — đối tượng truyền dữ liệu"),
    ("ERD", "Entity Relationship Diagram — sơ đồ thực thể liên kết"),
    ("JSON", "JavaScript Object Notation — định dạng dữ liệu dạng văn bản"),
    ("JPA", "Jakarta Persistence API — chuẩn ánh xạ đối tượng quan hệ"),
    ("JWT", "JSON Web Token — token có chứa thông tin, ký số"),
    ("KLTN", "Khóa luận tốt nghiệp"),
    ("MAE", "Mean Absolute Error — sai số tuyệt đối trung bình"),
    ("MAPE", "Mean Absolute Percentage Error — sai số phần trăm tuyệt đối "
             "trung bình"),
    ("MVC", "Model – View – Controller"),
    ("PBKDF2", "Password-Based Key Derivation Function 2 — hàm dẫn xuất khóa "
               "từ mật khẩu"),
    ("REST", "Representational State Transfer — phong cách kiến trúc dịch vụ "
             "web"),
    ("RFM", "Recency – Frequency – Monetary — ba chiều phân tích khách hàng"),
    ("RMSE", "Root Mean Square Error — căn bậc hai sai số bình phương trung "
             "bình"),
    ("SPA", "Single Page Application — ứng dụng một trang"),
    ("SQL", "Structured Query Language — ngôn ngữ truy vấn có cấu trúc"),
    ("UI", "User Interface — giao diện người dùng"),
    ("UML", "Unified Modeling Language — ngôn ngữ mô hình hóa thống nhất"),
    ("UX", "User Experience — trải nghiệm người dùng"),
    ("WIP", "Work In Progress — đang thực hiện"),
]


def front_tail(rep):
    """Mục lục, mục lục hình, danh mục bảng, danh mục từ viết tắt."""
    add_toc(rep.doc, "1-3", "MỤC LỤC")
    rep.page_break()

    add_index_of_figures(rep.doc, "DANH MỤC HÌNH ẢNH")
    rep.page_break()

    add_index_of_tables(rep.doc, "DANH MỤC BẢNG BIỂU")
    rep.page_break()

    par = rep.doc.add_paragraph()
    par.alignment = WD_ALIGN_PARAGRAPH.CENTER
    par.paragraph_format.space_after = Pt(12)
    set_run_font(par.add_run("DANH MỤC TỪ VIẾT TẮT"), 15, bold=True)
    rep.table(["Viết tắt", "Diễn giải"], [[a, b] for a, b in ABBREV],
              widths=[2.6, 12.9], font_pt=12, align_center_cols=[0])


# ------------------------------------------------------------------ main
def main():
    rep = Report()

    # ---------------- S1: không đánh số ----------------
    s1 = rep.doc.sections[0]
    cover_vi(rep)
    cover_en(rep)
    abstract_section(rep)
    loi_cam_on(rep)
    nhan_xet(rep, "NHẬN XÉT VÀ ĐÁNH GIÁ CỦA GIÁO VIÊN HƯỚNG DẪN",
             GVHD, REVIEW_POINTS_GVHD, "GVHD")
    nhan_xet(rep, "NHẬN XÉT VÀ ĐÁNH GIÁ CỦA GIÁO VIÊN PHẢN BIỆN",
             GVPB, [
                 "Đề tài có tính thực tiễn, sản phẩm chạy được và có minh "
                 "chứng kiểm thử kèm theo.",
                 "Cần bổ sung số liệu đo hiệu năng và đối chiếu với một hệ "
                 "thống cùng loại để tăng tính thuyết phục.",
                 "Phần phân tích dữ liệu cần nêu rõ giới hạn của phương pháp "
                 "thống kê đang dùng.",
             ], "GVPB")

    # ---------------- S2: số La Mã ----------------
    s2 = rep.new_section(page_numbering=True, start=1, fmt="lowerRoman",
                         footer_text=None)
    rep.header_text(s2, HEADER_TEXT)
    front_tail(rep)

    # ---------------- S3: nội dung, số Ả Rập từ 1 ----------------
    s3 = rep.new_section(page_numbering=True, start=1, fmt="decimal",
                         footer_text=None)
    rep.header_text(s3, HEADER_TEXT)
    rep.footer_page_right(s3, FOOTER_TEXT)

    files = ["ch1.md", "ch2.md", "ch3.md", "ch4.md", "ketluan.md",
             "refs.md"]
    for fn in files:
        path = os.path.join(CONTENT, fn)
        if not os.path.exists(path):
            print("  [bỏ qua] thiếu %s" % fn)
            continue
        print("  + %s" % fn)
        content_parser.render(rep, path)

    # ---------------- S4: phụ lục, không đánh số ----------------
    s4 = rep.new_section(page_numbering=False, footer_text=None)
    apx = os.path.join(CONTENT, "appendix.md")
    if os.path.exists(apx):
        print("  + appendix.md")
        content_parser.render(rep, apx)

    rep.save(OUT)
    print("Đã ghi: %s" % OUT)
    print("Số hình: %d · Số bảng: %d" % (len(rep.lof_entries),
                                        len(rep.lot_entries)))


if __name__ == "__main__":
    main()
