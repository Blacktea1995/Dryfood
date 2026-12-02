# -*- coding: utf-8 -*-
"""
Bộ phân tích nội dung dạng văn bản (markup rút gọn) rồi đẩy vào docx_lib.Report.

Markup:
  # Tiêu đề chương        -> Heading 1 (ngắt trang trước)
  ## 1.1. Tiêu đề        -> Heading 2
  ### 1.1.1. Tiêu đề     -> Heading 3
  #### Tiêu đề            -> Heading 4
  - mục                    -> gạch đầu dòng
  1. mục                   -> đánh số
  > đoạn                   -> trích dẫn (nghiêng, thụt lề)
  ! ghi chú                -> ghi chú nhỏ (11pt, nghiêng)
  [FIG:đường/dẫn.png | Hình 3.7 - Chú thích | 15.5]
  [TABLE Chú thích | 2c,5,5]
  | ô | ô |
  | --- | --- |
  | ô | ô |
  [END]
  [CODE]
  ...
  [ENDCODE]
  [PB]                     -> ngắt trang
  [CENTER] dòng chữ        -> đoạn canh giữa
  [BOLD] dòng chữ          -> đoạn canh giữa, đậm
  dòng thường              -> đoạn văn (canh đều, thụt đầu dòng 1 cm)
Mọi đường dẫn hình tính từ thư mục gốc docs/thesis.
"""
import os
import re

BASE = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))

RE_H1 = re.compile(r"^#\s+(.*)$")
RE_H2 = re.compile(r"^##\s+(.*)$")
RE_H3 = re.compile(r"^###\s+(.*)$")
RE_H4 = re.compile(r"^####\s+(.*)$")
RE_BULLET = re.compile(r"^[-*]\s+(.*)$")
RE_NUM = re.compile(r"^(\d+)[.)]\s+(.*)$")


def _resolve(p):
    p = p.strip().replace("\\", "/")
    if os.path.isabs(p):
        return p
    return os.path.normpath(os.path.join(BASE, p))


def _split_pipes(line):
    s = line.strip()
    if s.startswith("|"):
        s = s[1:]
    if s.endswith("|"):
        s = s[:-1]
    return [c.strip() for c in s.split("|")]


def parse_table_spec(spec):
    """'Bảng 2.1 - Chú thích | 2c,5,5' -> (caption, widths, center_cols)"""
    parts = [x.strip() for x in spec.split("|")]
    caption = parts[0] if parts else None
    widths = None
    center = []
    if len(parts) > 1 and parts[1]:
        raw = [x.strip() for x in parts[1].split(",")]
        widths = []
        for k, w in enumerate(raw):
            c = w.lower().endswith("c")
            widths.append(float(w[:-1] if c else w))
            if c:
                center.append(k)
    return caption, widths, center


def render(rep, path, toc_hook=None):
    """Đọc tệp markup và sinh nội dung vào Report."""
    with open(path, encoding="utf-8") as fh:
        lines = fh.read().split("\n")

    i = 0
    n = len(lines)
    first_par = True
    while i < n:
        raw = lines[i]
        line = raw.rstrip()
        stripped = line.strip()

        # bỏ qua dòng trống
        if not stripped:
            i += 1
            continue

        # ---- hình ----
        if stripped.startswith("[FIG:"):
            body = stripped[5:].rstrip("]")
            parts = [x.strip() for x in body.split("|")]
            p = _resolve(parts[0])
            cap = parts[1] if len(parts) > 1 else ""
            w = float(parts[2]) if len(parts) > 2 else 15.5
            mh = float(parts[3]) if len(parts) > 3 else 17.5
            if not os.path.exists(p):
                raise SystemExit("Thiếu hình: %s" % p)
            rep.figure(p, cap, width_cm=w, max_h_cm=mh)
            i += 1
            continue

        # ---- bảng ----
        if stripped.startswith("[TABLE"):
            spec = stripped[6:].strip()
            if spec.endswith("]"):
                spec = spec[:-1]
            caption, widths, center = parse_table_spec(spec)
            i += 1
            headers = None
            rows = []
            while i < n and not lines[i].strip().startswith("[END]"):
                row = lines[i].strip()
                i += 1
                if not row.startswith("|"):
                    continue
                cells = _split_pipes(row)
                if all(re.fullmatch(r":?-{2,}:?", c) for c in cells if c):
                    continue
                if headers is None:
                    headers = cells
                else:
                    rows.append(cells)
            i += 1
            rep.table(headers or [], rows, widths=widths, caption=caption,
                      align_center_cols=center)
            continue

        # ---- khối mã ----
        if stripped.startswith("[CODE"):
            i += 1
            buf = []
            while i < n and not lines[i].strip().startswith("[ENDCODE]"):
                buf.append(lines[i])
                i += 1
            i += 1
            rep.code("\n".join(buf))
            continue

        # ---- điều khiển ----
        if stripped == "[PB]":
            rep.page_break()
            i += 1
            continue
        if stripped.startswith("[CENTER]"):
            rep.p(stripped[8:].strip(), align="center", indent_first=False)
            i += 1
            continue
        if stripped.startswith("[BOLD]"):
            rep.p(stripped[6:].strip(), bold=True, align="center",
                  indent_first=False)
            i += 1
            continue
        if stripped.startswith("[RIGHT]"):
            rep.p(stripped[7:].strip(), align="right", indent_first=False)
            i += 1
            continue
        if stripped.startswith("[BLANK"):
            k = re.search(r"\[BLANK\s*(\d*)\]", stripped)
            cnt = int(k.group(1)) if k and k.group(1) else 1
            for _ in range(cnt):
                rep.p("", indent_first=False)
            i += 1
            continue

        # ---- tiêu đề ----
        m = RE_H4.match(stripped)
        if m:
            rep.h4(m.group(1).strip())
            i += 1
            continue
        m = RE_H3.match(stripped)
        if m:
            rep.h3(m.group(1).strip())
            i += 1
            continue
        m = RE_H2.match(stripped)
        if m:
            rep.h2(m.group(1).strip())
            i += 1
            continue
        m = RE_H1.match(stripped)
        if m:
            rep.chapter(m.group(1).strip())
            i += 1
            continue

        # ---- danh sách ----
        if RE_BULLET.match(stripped):
            items = []
            while i < n and RE_BULLET.match(lines[i].strip()):
                items.append(RE_BULLET.match(lines[i].strip()).group(1))
                i += 1
            rep.bullets(items)
            continue

        if RE_NUM.match(stripped):
            items = []
            while i < n and RE_NUM.match(lines[i].strip()):
                items.append(RE_NUM.match(lines[i].strip()).group(2))
                i += 1
            rep.numbered(items)
            continue

        # ---- trích dẫn / ghi chú ----
        if stripped.startswith(">"):
            rep.p(stripped[1:].strip(), italic=True, indent_first=False)
            i += 1
            continue
        if stripped.startswith("!"):
            par = rep.p(stripped[1:].strip(), italic=True, indent_first=False,
                        size=11)
            par.paragraph_format.left_indent = __import__(
                "docx.shared", fromlist=["Cm"]).Cm(0.6)
            i += 1
            continue

        # ---- đoạn văn ----
        buf = [stripped]
        i += 1
        while i < n:
            nxt = lines[i].strip()
            if (not nxt or nxt.startswith("#") or nxt.startswith("[")
                    or RE_BULLET.match(nxt) or RE_NUM.match(nxt)
                    or nxt.startswith(">") or nxt.startswith("!")):
                break
            buf.append(nxt)
            i += 1
        rep.p(" ".join(buf))
