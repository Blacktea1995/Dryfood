# -*- coding: utf-8 -*-
"""
Thư viện dựng báo cáo KLTN bằng python-docx.

Quy ước theo "MAU BAO CAO KLTN-BT HOC PHAN" của khoa:
  - Times New Roman 13, giãn dòng 1,5
  - lề trên 3 cm, dưới 3 cm, trái 3,5 cm, phải 2 cm
  - số trang ở phía dưới bên phải, bắt đầu từ 1 tại Chương 1
  - phụ lục không đánh số trang
  - tiêu đề bảng đặt TRÊN bảng, tiêu đề hình đặt DƯỚI hình, canh giữa
"""
import io
import os

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK, WD_LINE_SPACING
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor, Emu

FONT = "Times New Roman"
BODY_PT = 13
CAPTION_PT = 13

TEXT_W_CM = 21.0 - 3.5 - 2.0  # 15.5 cm


# --------------------------------------------------------------------------
# thấp tầng: xml helper
# --------------------------------------------------------------------------
def _el(tag, **attrs):
    e = OxmlElement(tag)
    for k, v in attrs.items():
        e.set(qn(k), str(v))
    return e


def set_run_font(run, size=BODY_PT, bold=None, italic=None, color=None,
                 name=FONT):
    run.font.name = name
    run.font.size = Pt(size)
    if bold is not None:
        run.bold = bold
    if italic is not None:
        run.italic = italic
    if color is not None:
        run.font.color.rgb = RGBColor(*color)
    rpr = run._element.get_or_add_rPr()
    rf = rpr.find(qn("w:rFonts"))
    if rf is None:
        rf = _el("w:rFonts")
        rpr.append(rf)
    for a in ("w:ascii", "w:hAnsi", "w:cs", "w:eastAsia"):
        rf.set(qn(a), name)


def _style_font(style, size, bold=False, italic=False, name=FONT,
                color=None):
    style.font.name = name
    style.font.size = Pt(size)
    style.font.bold = bold
    style.font.italic = italic
    if color is not None:
        style.font.color.rgb = RGBColor(*color)
    rpr = style.element.get_or_add_rPr()
    rf = rpr.find(qn("w:rFonts"))
    if rf is None:
        rf = _el("w:rFonts")
        rpr.append(rf)
    for a in ("w:ascii", "w:hAnsi", "w:cs", "w:eastAsia"):
        rf.set(qn(a), name)


def _shade(cell, hexcolor):
    tcpr = cell._tc.get_or_add_tcPr()
    tcpr.append(_el("w:shd", **{"w:val": "clear", "w:color": "auto",
                               "w:fill": hexcolor}))


def _cell_margins(table, top=40, bottom=40, left=90, right=90):
    tblPr = table._tbl.tblPr
    mar = _el("w:tblCellMar")
    for side, v in (("top", top), ("left", left), ("bottom", bottom),
                    ("right", right)):
        mar.append(_el("w:%s" % side, **{"w:w": v, "w:type": "dxa"}))
    tblPr.append(mar)


def _repeat_header(row):
    trPr = row._tr.get_or_add_trPr()
    trPr.append(_el("w:tblHeader"))


def _keep_with_next(par):
    par.paragraph_format.keep_with_next = True


# --------------------------------------------------------------------------
# trường động: PAGE / NUMPAGES / mục lục
# --------------------------------------------------------------------------
def add_field(par, instr, placeholder="1"):
    r = par.add_run()
    fc = _el("w:fldChar", **{"w:fldCharType": "begin"})
    it = OxmlElement("w:instrText")
    it.set(qn("xml:space"), "preserve")
    it.text = instr
    sep = _el("w:fldChar", **{"w:fldCharType": "separate"})
    t = OxmlElement("w:t")
    t.text = placeholder
    end = _el("w:fldChar", **{"w:fldCharType": "end"})
    r._element.append(fc)
    r._element.append(it)
    r._element.append(sep)
    r._element.append(t)
    r._element.append(end)
    return r


def add_toc(container, levels="1-3", title="MỤC LỤC"):
    p = container.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_after = Pt(12)
    set_run_font(p.add_run(title), 15, bold=True)

    p = container.add_paragraph()
    add_field(p, r'TOC \o "%s" \h \z \u' % levels, "Nhấn F9 để cập nhật mục lục")


def add_index_of_figures(container, title="DANH MỤC HÌNH ẢNH"):
    p = container.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_after = Pt(12)
    set_run_font(p.add_run(title), 15, bold=True)

    p = container.add_paragraph()
    add_field(p, r'TOC \h \z \t "Caption,1"', "Nhấn F9 để cập nhật")


def add_index_of_tables(container, title="DANH MỤC BẢNG BIỂU"):
    p = container.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_after = Pt(12)
    set_run_font(p.add_run(title), 15, bold=True)

    p = container.add_paragraph()
    add_field(p, r'TOC \h \z \t "TableCaption,1"', "Nhấn F9 để cập nhật")


# --------------------------------------------------------------------------
# Report: bọc Document với API thuận tiện
# --------------------------------------------------------------------------
class Report(object):
    def __init__(self):
        self.doc = Document()
        self._setup_page()
        self._setup_styles()
        self._fig_n = {}
        self._tbl_n = {}
        self._chap = 0
        self.lof_entries = []
        self.lot_entries = []

    # ---------------- thiết lập ----------------
    def _setup_page(self):
        s = self.doc.sections[0]
        s.page_width = Cm(21.0)
        s.page_height = Cm(29.7)
        s.top_margin = Cm(3.0)
        s.bottom_margin = Cm(3.0)
        s.left_margin = Cm(3.5)
        s.right_margin = Cm(2.0)
        s.header_distance = Cm(1.5)
        s.footer_distance = Cm(1.5)

    def _setup_styles(self):
        st = self.doc.styles

        n = st["Normal"]
        _style_font(n, BODY_PT)
        pf = n.paragraph_format
        pf.line_spacing_rule = WD_LINE_SPACING.ONE_POINT_FIVE
        pf.space_before = Pt(0)
        pf.space_after = Pt(0)
        pf.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY

        for lvl, size in ((1, 15), (2, 14), (3, 13), (4, 13)):
            h = st["Heading %d" % lvl]
            _style_font(h, size, bold=True, color=(0, 0, 0))
            h.paragraph_format.space_before = Pt(12 if lvl <= 2 else 8)
            h.paragraph_format.space_after = Pt(6)
            h.paragraph_format.line_spacing_rule = WD_LINE_SPACING.ONE_POINT_FIVE
            h.paragraph_format.keep_with_next = True
            h.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.LEFT

        cap = st["Caption"]
        _style_font(cap, CAPTION_PT, italic=False, color=(0, 0, 0))
        cap.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.CENTER
        cap.paragraph_format.space_before = Pt(4)
        cap.paragraph_format.space_after = Pt(10)
        cap.paragraph_format.line_spacing_rule = WD_LINE_SPACING.SINGLE

        from docx.enum.style import WD_STYLE_TYPE
        if "TableCaption" not in [x.name for x in st]:
            tc = st.add_style("TableCaption", WD_STYLE_TYPE.PARAGRAPH)
            tc.base_style = cap
            _style_font(tc, CAPTION_PT, italic=False, color=(0, 0, 0))
            tc.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.CENTER
            tc.paragraph_format.space_before = Pt(8)
            tc.paragraph_format.space_after = Pt(4)
            tc.paragraph_format.line_spacing_rule = WD_LINE_SPACING.SINGLE
            tc.paragraph_format.keep_with_next = True

    # ---------------- cấu trúc ----------------
    def chapter(self, text, new_page=True):
        self._chap += 1
        if new_page and not getattr(self, "_fresh_section", False):
            self.page_break()
        self._fresh_section = False
        h = self.doc.add_heading(level=1)
        h.alignment = WD_ALIGN_PARAGRAPH.CENTER
        set_run_font(h.add_run(text), 15, bold=True)
        return h

    def h1(self, text, new_page=True):
        return self.chapter(text, new_page)

    def h2(self, text):
        h = self.doc.add_heading(level=2)
        set_run_font(h.add_run(text), 14, bold=True)
        return h

    def h3(self, text):
        h = self.doc.add_heading(level=3)
        set_run_font(h.add_run(text), 13, bold=True)
        return h

    def h4(self, text):
        h = self.doc.add_heading(level=4)
        set_run_font(h.add_run(text), 13, bold=True, italic=True)
        return h

    def p(self, text, bold=False, italic=False, align=None, size=None,
          indent_first=True, space_after=0):
        par = self.doc.add_paragraph()
        if align == "center":
            par.alignment = WD_ALIGN_PARAGRAPH.CENTER
        elif align == "right":
            par.alignment = WD_ALIGN_PARAGRAPH.RIGHT
        elif align == "left":
            par.alignment = WD_ALIGN_PARAGRAPH.LEFT
        if indent_first:
            par.paragraph_format.first_line_indent = Cm(1.0)
        if space_after:
            par.paragraph_format.space_after = Pt(space_after)
        self._rich(par, text, size=size or BODY_PT)
        return par

    def _rich(self, par, text, size=BODY_PT, base_bold=False, base_italic=False):
        """Hỗ trợ **đậm**, *nghiêng*, `mono` trong một đoạn."""
        i = 0
        buf = ""
        bold = base_bold
        italic = base_italic
        mono = False
        while i < len(text):
            two = text[i:i + 2]
            ch = text[i]
            if two == "**":
                if buf:
                    r = par.add_run(buf)
                    set_run_font(r, size, bold=bold, italic=italic,
                                 name="Consolas" if mono else FONT)
                    if mono:
                        r.font.size = Pt(size - 1.5)
                    buf = ""
                bold = not bold
                i += 2
                continue
            if ch == "`":
                if buf:
                    r = par.add_run(buf)
                    set_run_font(r, size, bold=bold, italic=italic,
                                 name="Consolas" if mono else FONT)
                    if mono:
                        r.font.size = Pt(size - 1.5)
                    buf = ""
                mono = not mono
                i += 1
                continue
            if ch == "*":
                if buf:
                    r = par.add_run(buf)
                    set_run_font(r, size, bold=bold, italic=italic,
                                 name="Consolas" if mono else FONT)
                    if mono:
                        r.font.size = Pt(size - 1.5)
                    buf = ""
                italic = not italic
                i += 1
                continue
            buf += ch
            i += 1
        if buf:
            r = par.add_run(buf)
            set_run_font(r, size, bold=bold, italic=italic,
                         name="Consolas" if mono else FONT)
            if mono:
                r.font.size = Pt(size - 1.5)

    def bullets(self, items, style="List Paragraph", indent=1.0):
        for it in items:
            par = self.doc.add_paragraph(style="List Bullet" if style is None
                                         else style)
            par.paragraph_format.left_indent = Cm(indent)
            par.paragraph_format.first_line_indent = Cm(-0.6)
            par.paragraph_format.line_spacing_rule = (
                WD_LINE_SPACING.ONE_POINT_FIVE)
            par.paragraph_format.space_after = Pt(3)
            par.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
            self._rich(par, "•\t" + it if "List Bullet" != style else it)

    def numbered(self, items, start=1):
        for k, it in enumerate(items, start):
            par = self.doc.add_paragraph()
            par.paragraph_format.left_indent = Cm(1.0)
            par.paragraph_format.first_line_indent = Cm(-0.6)
            par.paragraph_format.line_spacing_rule = (
                WD_LINE_SPACING.ONE_POINT_FIVE)
            par.paragraph_format.space_after = Pt(3)
            par.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
            self._rich(par, "%d.\t%s" % (k, it))

    def code(self, text, size=10.5, caption=None):
        t = self.doc.add_table(rows=1, cols=1)
        t.alignment = WD_TABLE_ALIGNMENT.CENTER
        cell = t.cell(0, 0)
        cell.width = Cm(TEXT_W_CM)
        _shade(cell, "F4F4F4")
        _cell_margins(t, 60, 60, 120, 120)
        par = cell.paragraphs[0]
        par.paragraph_format.line_spacing_rule = WD_LINE_SPACING.SINGLE
        par.paragraph_format.space_after = Pt(0)
        par.alignment = WD_ALIGN_PARAGRAPH.LEFT
        lines = text.strip("\n").split("\n")
        for k, line in enumerate(lines):
            if k:
                par = cell.add_paragraph()
                par.paragraph_format.line_spacing_rule = (
                    WD_LINE_SPACING.SINGLE)
                par.paragraph_format.space_after = Pt(0)
                par.alignment = WD_ALIGN_PARAGRAPH.LEFT
            r = par.add_run(line if line else " ")
            set_run_font(r, size, name="Consolas")
        self.doc.add_paragraph().paragraph_format.space_after = Pt(2)
        return t

    def page_break(self):
        p = self.doc.add_paragraph()
        p.add_run().add_break(WD_BREAK.PAGE)
        return p

    # ---------------- hình ----------------
    def figure(self, path, caption, width_cm=TEXT_W_CM, max_h_cm=17.5):
        from PIL import Image
        w, h = Image.open(path).size
        if w > 0:
            h_at_w = width_cm * h / float(w)
            if h_at_w > max_h_cm:
                width_cm = max_h_cm * w / float(h)
        par = self.doc.add_paragraph()
        par.alignment = WD_ALIGN_PARAGRAPH.CENTER
        par.paragraph_format.space_before = Pt(6)
        par.paragraph_format.space_after = Pt(2)
        par.paragraph_format.line_spacing_rule = WD_LINE_SPACING.SINGLE
        par.paragraph_format.keep_with_next = True
        par.add_run().add_picture(path, width=Cm(width_cm))

        cap = self.doc.add_paragraph(style="Caption")
        cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
        set_run_font(cap.add_run(caption), CAPTION_PT)
        self.lof_entries.append(caption)
        return par

    # ---------------- bảng ----------------
    def table(self, headers, rows, widths=None, caption=None, font_pt=12,
              header_fill="E8EEE9", align_center_cols=None, note=None):
        if caption:
            cap = self.doc.add_paragraph(style="TableCaption")
            cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
            cap.paragraph_format.keep_with_next = True
            set_run_font(cap.add_run(caption), CAPTION_PT)
            self.lot_entries.append(caption)

        t = self.doc.add_table(rows=1, cols=len(headers))
        t.style = "Table Grid"
        t.alignment = WD_TABLE_ALIGNMENT.CENTER
        t.autofit = False
        _cell_margins(t)

        if widths is None:
            widths = [TEXT_W_CM / len(headers)] * len(headers)
        else:
            tot = sum(widths)
            widths = [w * TEXT_W_CM / tot for w in widths]

        hdr = t.rows[0]
        _repeat_header(hdr)
        for k, htxt in enumerate(headers):
            c = hdr.cells[k]
            c.width = Cm(widths[k])
            _shade(c, header_fill)
            par = c.paragraphs[0]
            par.alignment = WD_ALIGN_PARAGRAPH.CENTER
            par.paragraph_format.line_spacing_rule = WD_LINE_SPACING.SINGLE
            par.paragraph_format.space_after = Pt(1)
            par.paragraph_format.space_before = Pt(1)
            self._rich(par, htxt, size=font_pt, base_bold=True)

        center = set(align_center_cols or [])
        for r in rows:
            cells = t.add_row().cells
            for k, val in enumerate(r):
                c = cells[k]
                c.width = Cm(widths[k])
                par = c.paragraphs[0]
                par.alignment = (WD_ALIGN_PARAGRAPH.CENTER if k in center
                                 else WD_ALIGN_PARAGRAPH.LEFT)
                par.paragraph_format.line_spacing_rule = (
                    WD_LINE_SPACING.SINGLE)
                par.paragraph_format.space_after = Pt(1)
                par.paragraph_format.space_before = Pt(1)
                self._rich(par, "" if val is None else str(val),
                           size=font_pt)

        p = self.doc.add_paragraph()
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.line_spacing_rule = WD_LINE_SPACING.SINGLE
        if note:
            p.alignment = WD_ALIGN_PARAGRAPH.LEFT
            self._rich(p, note, size=11, base_italic=True)
        return t

    # ---------------- section & header/footer ----------------
    def new_section(self, page_numbering=False, start=None, footer_text=None,
                    fmt="decimal"):
        s = self.doc.add_section(WD_SECTION.NEW_PAGE)
        s.page_width = Cm(21.0)
        s.page_height = Cm(29.7)
        s.top_margin = Cm(3.0)
        s.bottom_margin = Cm(3.0)
        s.left_margin = Cm(3.5)
        s.right_margin = Cm(2.0)
        s.header_distance = Cm(1.5)
        s.footer_distance = Cm(1.5)
        s.footer.is_linked_to_previous = False
        s.header.is_linked_to_previous = False
        if page_numbering:
            self._set_page_numbering(s, start, fmt)
        else:
            self._set_page_numbering(s, None, "decimal")
        if footer_text is not None:
            self._footer_left(s, footer_text)
        self._fresh_section = True
        return s

    def _set_page_numbering(self, section, start, fmt="decimal"):
        sectPr = section._sectPr
        for old in sectPr.findall(qn("w:pgNumType")):
            sectPr.remove(old)
        attrs = {"w:fmt": fmt}
        if start is not None:
            attrs["w:start"] = str(start)
        sectPr.append(_el("w:pgNumType", **attrs))

    def _footer_left(self, section, text):
        par = section.footer.paragraphs[0]
        par.alignment = WD_ALIGN_PARAGRAPH.LEFT
        par.paragraph_format.space_before = Pt(0)
        par.paragraph_format.space_after = Pt(0)
        if text:
            set_run_font(par.add_run(text), 11, italic=True)

    def footer_page_right(self, section, text=None, rule=True):
        """Số trang bên phải; chữ bên trái (tuỳ chọn)."""
        par = section.footer.paragraphs[0]
        par.paragraph_format.space_before = Pt(0)
        par.paragraph_format.space_after = Pt(0)
        for r in list(par.runs):
            r._element.getparent().remove(r._element)
        # tab stop phải tại mép lề phải
        pPr = par._p.get_or_add_pPr()
        tabs = pPr.find(qn("w:tabs"))
        if tabs is None:
            tabs = _el("w:tabs")
            pPr.append(tabs)
        tabs.append(_el("w:tab", **{"w:val": "right",
                                    "w:pos": int(TEXT_W_CM * 567)}))
        if text:
            set_run_font(par.add_run(text + "\t"), 11, italic=True)
        else:
            set_run_font(par.add_run("\t"), 11)
        r = add_field(par, " PAGE ", "1")
        set_run_font(r, 12)
        par.alignment = WD_ALIGN_PARAGRAPH.LEFT

        if rule:
            _bottom_border(par)

    def header_text(self, section, text):
        par = section.header.paragraphs[0]
        par.alignment = WD_ALIGN_PARAGRAPH.CENTER
        par.paragraph_format.space_after = Pt(0)
        set_run_font(par.add_run(text), 11, italic=True)
        _bottom_border(par)

    # ---------------- lưu ----------------
    def save(self, path):
        d = os.path.dirname(path)
        if d and not os.path.isdir(d):
            os.makedirs(d)
        self.doc.save(path)
        return path


def _bottom_border(par):
    pPr = par._p.get_or_add_pPr()
    pbdr = _el("w:pBdr")
    pbdr.append(_el("w:bottom", **{"w:val": "single", "w:sz": "4",
                                  "w:space": "1", "w:color": "808080"}))
    pPr.append(pbdr)


def blank_paragraphs(doc, n=1):
    for _ in range(n):
        p = doc.add_paragraph()
        p.paragraph_format.space_after = Pt(0)
