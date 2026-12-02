
$ErrorActionPreference = "Stop"
$docx = "C:\\Users\\Admin\\Downloads\\Dry_food\\Dryfood\\docs\\thesis\\build\\out\\KLTN_Dryfood.docx"
$pdf  = "C:\\Users\\Admin\\Downloads\\Dry_food\\Dryfood\\docs\\thesis\\build\\out\\KLTN_Dryfood.pdf"
$word = New-Object -ComObject Word.Application
$word.Visible = $false
$word.DisplayAlerts = 0
try {
    $doc = $word.Documents.Open($docx, $false, $false)
    # phân trang lại TRƯỚC, rồi mới cập nhật mục lục (nếu không sẽ lệch số trang)
    $doc.Repaginate()
    foreach ($toc in $doc.TablesOfContents) { $toc.Update() | Out-Null }
    foreach ($tof in $doc.TablesOfFigures) { $tof.Update() | Out-Null }
    $doc.Repaginate()
    foreach ($toc in $doc.TablesOfContents) { $toc.Update() | Out-Null }
    foreach ($tof in $doc.TablesOfFigures) { $tof.Update() | Out-Null }
    $doc.Fields.Update() | Out-Null
    $doc.Repaginate()
    $pages = $doc.ComputeStatistics(2)   # wdStatisticPages
    $words = $doc.ComputeStatistics(0)   # wdStatisticWords
    $doc.Save()
    $doc.ExportAsFixedFormat($pdf, 17)   # wdExportFormatPDF
    $doc.Close($false)
    Write-Output "PAGES=$pages"
    Write-Output "WORDS=$words"
} finally {
    $word.Quit()
}
