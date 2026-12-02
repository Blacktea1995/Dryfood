$ErrorActionPreference="Stop"
$docx = "C:\Users\Admin\Downloads\Dry_food\Dryfood\docs\thesis\build\out\KLTN_Dryfood.docx"
$word = New-Object -ComObject Word.Application
$word.Visible = $false
$doc = $word.Documents.Open($docx, $false, $true)
Write-Output ("SECTIONS=" + $doc.Sections.Count)
foreach ($s in $doc.Sections) {
  $ft = ""
  foreach ($f in $s.Footers) { $ft += "[" + $f.Index + ":" + $f.Range.Text.Replace("`r","") + "]" }
  $hd = ""
  foreach ($h in $s.Headers) { $hd += "[" + $h.Index + ":" + $h.Range.Text.Replace("`r","") + "]" }
  Write-Output ("sec " + $s.Index + " pages=" + $s.Range.Information(4) + " footer=" + $ft + " header=" + $hd)
}
Write-Output ("TOC=" + $doc.TablesOfContents.Count + " TOF=" + $doc.TablesOfFigures.Count)
$i=0
foreach ($t in $doc.TablesOfContents) { $i++; Write-Output ("TOC" + $i + " paras=" + $t.Range.Paragraphs.Count) }
$i=0
foreach ($t in $doc.TablesOfFigures) { $i++; Write-Output ("TOF" + $i + " paras=" + $t.Range.Paragraphs.Count) }
$doc.Close($false); $word.Quit()
