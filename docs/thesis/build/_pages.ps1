$ErrorActionPreference="Stop"
$docx = "C:\Users\Admin\Downloads\Dry_food\Dryfood\docs\thesis\build\out\KLTN_Dryfood.docx"
$word = New-Object -ComObject Word.Application
$word.Visible = $false
$doc = $word.Documents.Open($docx, $false, $true)
foreach ($p in $doc.Paragraphs) {
  $s = $p.Style.NameLocal
  if ($s -like "Heading 1*" -or $s -like "Heading 2*") {
    $t = $p.Range.Text.Trim()
    if ($t.Length -gt 70) { $t = $t.Substring(0,70) }
    Write-Output ("{0}`t{1}`t{2}" -f $s, $p.Range.Information(3), $t)
  }
}
$doc.Close($false)
$word.Quit()
