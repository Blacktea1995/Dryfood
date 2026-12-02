# -*- coding: utf-8 -*-
"""
Cập nhật mục lục (TOC/LoF/LoT) bằng Word COM rồi xuất PDF.
Chạy: python update_and_export.py <đường-dẫn-file.docx> [<pdf-ra>]
"""
import os
import sys

PS_TEMPLATE = r'''
$ErrorActionPreference = "Stop"
$docx = "{docx}"
$pdf  = "{pdf}"
$word = New-Object -ComObject Word.Application
$word.Visible = $false
$word.DisplayAlerts = 0
try {{
    $doc = $word.Documents.Open($docx, $false, $false)
    # phân trang lại TRƯỚC, rồi mới cập nhật mục lục (nếu không sẽ lệch số trang)
    $doc.Repaginate()
    foreach ($toc in $doc.TablesOfContents) {{ $toc.Update() | Out-Null }}
    foreach ($tof in $doc.TablesOfFigures) {{ $tof.Update() | Out-Null }}
    $doc.Repaginate()
    foreach ($toc in $doc.TablesOfContents) {{ $toc.Update() | Out-Null }}
    foreach ($tof in $doc.TablesOfFigures) {{ $tof.Update() | Out-Null }}
    $doc.Fields.Update() | Out-Null
    $doc.Repaginate()
    $pages = $doc.ComputeStatistics(2)   # wdStatisticPages
    $words = $doc.ComputeStatistics(0)   # wdStatisticWords
    $doc.Save()
    $doc.ExportAsFixedFormat($pdf, 17)   # wdExportFormatPDF
    $doc.Close($false)
    Write-Output "PAGES=$pages"
    Write-Output "WORDS=$words"
}} finally {{
    $word.Quit()
}}
'''


def main():
    if len(sys.argv) < 2:
        raise SystemExit("dùng: python update_and_export.py <file.docx> [file.pdf]")
    docx = os.path.abspath(sys.argv[1])
    pdf = os.path.abspath(sys.argv[2]) if len(sys.argv) > 2 else \
        os.path.splitext(docx)[0] + ".pdf"
    script = PS_TEMPLATE.format(docx=docx.replace("\\", "\\\\"),
                                pdf=pdf.replace("\\", "\\\\"))
    ps1 = os.path.splitext(docx)[0] + "_update.ps1"
    with open(ps1, "w", encoding="utf-8-sig") as fh:
        fh.write(script)
    import subprocess
    r = subprocess.run(["powershell.exe", "-NoProfile", "-ExecutionPolicy",
                        "Bypass", "-File", ps1],
                       capture_output=True, text=True)
    print(r.stdout.strip())
    if r.returncode != 0:
        print("STDERR:", r.stderr.strip()[:4000])
        raise SystemExit(1)
    print("PDF:", pdf, os.path.getsize(pdf), "bytes")


if __name__ == "__main__":
    main()
