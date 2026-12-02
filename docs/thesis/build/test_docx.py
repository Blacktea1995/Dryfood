# -*- coding: utf-8 -*-
"""Kiểm tra nhanh khả năng dựng trang bằng một tài liệu thử."""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from docx_lib import Report, add_toc, add_index_of_figures, add_index_of_tables
import content_parser

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "out")
os.makedirs(OUT, exist_ok=True)


def build_demo():
    rep = Report()
    add_toc(rep.doc)
    rep.page_break()

    sec = rep.new_section(page_numbering=True, start=1)
    rep.header_text(sec, "Khóa luận tốt nghiệp — Xây dựng hệ thống thương mại điện tử "
                         "bán đồ khô DryFood")
    rep.footer_page_right(sec, "[HỌ TÊN SV 1] — [MSSV]")

    rep.chapter("CHƯƠNG 1: GIỚI THIỆU CHUNG")
    rep.h2("1.1. Lý do chọn đề tài")
    rep.p("Đây là đoạn thử để kiểm tra **chữ đậm**, *chữ nghiêng* và `tên_bảng` trong "
          "cùng một dòng, đúng phông Times New Roman 13, giãn dòng 1,5 và canh đều hai bên.")
    rep.bullets(["Mục thứ nhất", "Mục thứ hai"])
    rep.numbered(["Bước một", "Bước hai"])
    rep.table(["Cột A", "Cột B"], [["1", "2"], ["3", "4"]],
              widths=[2, 5], caption="Bảng 1.1 - Bảng thử",
              align_center_cols=[0])
    fig = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                       "..", "diagrams", "src", "out", "seq_02_dang_nhap.png")
    rep.figure(os.path.normpath(fig), "Hình 1.1 - Hình thử")

    rep.new_section(page_numbering=False)
    rep.chapter("PHỤ LỤC")
    rep.p("Phụ lục không đánh số trang.")

    return rep.save(os.path.join(OUT, "demo.docx"))


if __name__ == "__main__":
    p = build_demo()
    print("Đã tạo:", p)
