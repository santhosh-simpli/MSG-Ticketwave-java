$ErrorActionPreference = "Stop"

$DocsDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$BuildRoot = Join-Path $DocsDir "_generated_screenshot_walkthrough"
$DocxRoot = Join-Path $BuildRoot "docx"
$MediaDir = Join-Path $DocxRoot "word/media"
$ScreenshotDir = Join-Path $DocsDir "screenshots/end-to-end"
$DocxOut = Join-Path $DocsDir "MSG_Ticketwave_End_to_End_Screenshot_Walkthrough.docx"

function Reset-Dir($Path) {
    if (Test-Path -LiteralPath $Path) {
        Remove-Item -LiteralPath $Path -Recurse -Force
    }
    New-Item -ItemType Directory -Path $Path | Out-Null
}

function Write-Utf8($Path, $Content) {
    $dir = Split-Path -Parent $Path
    if ($dir -and -not (Test-Path -LiteralPath $dir)) {
        New-Item -ItemType Directory -Path $dir | Out-Null
    }
    [System.IO.File]::WriteAllText($Path, $Content, [System.Text.UTF8Encoding]::new($false))
}

function Zip-DirectoryOpenXml($SourceDir, $ZipPath) {
    Add-Type -AssemblyName System.IO.Compression
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    if (Test-Path -LiteralPath $ZipPath) { Remove-Item -LiteralPath $ZipPath -Force }
    $zip = [System.IO.Compression.ZipFile]::Open($ZipPath, [System.IO.Compression.ZipArchiveMode]::Create)
    try {
        $base = (Resolve-Path -LiteralPath $SourceDir).Path.TrimEnd('\')
        Get-ChildItem -LiteralPath $SourceDir -Recurse -File | ForEach-Object {
            $relative = $_.FullName.Substring($base.Length + 1).Replace('\', '/')
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $_.FullName, $relative, [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
        }
    } finally {
        $zip.Dispose()
    }
}

function Xml($Value) {
    return [System.Security.SecurityElement]::Escape([string]$Value)
}

function Para($Text, $Style = $null) {
    $styleXml = ""
    if ($Style) { $styleXml = "<w:pPr><w:pStyle w:val=`"$Style`"/></w:pPr>" }
    return "<w:p>$styleXml<w:r><w:t xml:space=`"preserve`">$(Xml $Text)</w:t></w:r></w:p>"
}

function Bullet($Text) {
    return "<w:p><w:pPr><w:pStyle w:val=`"ListParagraph`"/></w:pPr><w:r><w:t xml:space=`"preserve`">- $(Xml $Text)</w:t></w:r></w:p>"
}

function Table($Headers, $Rows) {
    $xml = "<w:tbl><w:tblPr><w:tblStyle w:val=`"TableGrid`"/><w:tblW w:w=`"0`" w:type=`"auto`"/><w:tblLook w:val=`"04A0`" w:firstRow=`"1`" w:lastRow=`"0`" w:firstColumn=`"1`" w:lastColumn=`"0`" w:noHBand=`"0`" w:noVBand=`"1`"/></w:tblPr>"
    $xml += "<w:tr>"
    foreach ($h in $Headers) {
        $xml += "<w:tc><w:tcPr><w:shd w:fill=`"E9EEF7`"/></w:tcPr><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>$(Xml $h)</w:t></w:r></w:p></w:tc>"
    }
    $xml += "</w:tr>"
    foreach ($row in $Rows) {
        $xml += "<w:tr>"
        foreach ($cell in $row) {
            $xml += "<w:tc><w:p><w:r><w:t xml:space=`"preserve`">$(Xml $cell)</w:t></w:r></w:p></w:tc>"
        }
        $xml += "</w:tr>"
    }
    $xml += "</w:tbl>"
    return $xml
}

function ImagePara($RelId, $Name, $DocPrId) {
    $cx = 8503920
    $cy = 5905500
    return @"
<w:p>
  <w:pPr><w:jc w:val="center"/></w:pPr>
  <w:r>
    <w:drawing>
      <wp:inline distT="0" distB="0" distL="0" distR="0" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
        <wp:extent cx="$cx" cy="$cy"/>
        <wp:effectExtent l="0" t="0" r="0" b="0"/>
        <wp:docPr id="$DocPrId" name="$(Xml $Name)"/>
        <wp:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect="1" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"/></wp:cNvGraphicFramePr>
        <a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
          <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
            <pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
              <pic:nvPicPr><pic:cNvPr id="0" name="$(Xml $Name)"/><pic:cNvPicPr/></pic:nvPicPr>
              <pic:blipFill><a:blip r:embed="$RelId" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>
              <pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>
            </pic:pic>
          </a:graphicData>
        </a:graphic>
      </wp:inline>
    </w:drawing>
  </w:r>
</w:p>
"@
}

$items = @(
    @{
        File = "01-account-login.png"
        Title = "1. Account and Demo Actor Login"
        Business = "Shows the application entry point, backend configuration, seeded demo actor selection, and account workflow area."
        Technical = "Validates that the Streamlit shell renders, the backend URL is configurable, and the account tab exposes login, registration, forgot-password, and profile controls."
    },
    @{
        File = "02-search-discovery-results.png"
        Title = "2. Guest Search and Discovery"
        Business = "Demonstrates that a guest can search routes and events and view available travel or event options."
        Technical = "Exercises GET /api/search and displays schedule summaries with route, operator, fare, currency, and availability data."
    },
    @{
        File = "03-schedule-results-load-seats.png"
        Title = "3. Schedule Results and Seat Load"
        Business = "Shows how a user reviews matching schedules and selects one to inspect inventory."
        Technical = "Exercises GET /api/schedules/{id} and GET /api/schedules/{id}/seats, storing the selected schedule and seat list in UI session state."
    },
    @{
        File = "04-seat-map-selection.png"
        Title = "4. Seat Map and Seat Selection"
        Business = "Demonstrates visible seat availability, seat class, price, and selected-seat totals before booking."
        Technical = "Shows computed display price from base fare plus seat modifier, and restricts selection to seats with AVAILABLE status."
    },
    @{
        File = "05-passenger-details-before-hold.png"
        Title = "5. Passenger Assignment"
        Business = "Shows how customer passenger details are assigned to selected seats before creating a hold."
        Technical = "Builds the passenger-seat assignment payload used by POST /api/bookings, using seeded passengers or new passenger data."
    },
    @{
        File = "06-booking-hold-created.png"
        Title = "6. Booking Hold and PNR Creation"
        Business = "Demonstrates that selected seats are temporarily reserved and a booking reference is generated."
        Technical = "Creates an INITIATED booking, generates a TW-prefixed PNR, creates booking items, and marks seats HELD with hold expiry."
    },
    @{
        File = "07-checkout-before-payment.png"
        Title = "7. Checkout Before Payment"
        Business = "Shows the checkout summary with passengers, selected seats, and total amount due."
        Technical = "Displays booking items and requires the payment request amount to match the booking total."
    },
    @{
        File = "08-payment-eticket-confirmed.png"
        Title = "8. Payment Confirmation and E-Ticket"
        Business = "Demonstrates that demo payment confirms the booking and issues ticket evidence."
        Technical = "Exercises POST /api/bookings/{id}/payments, records SUCCESS payment, marks booking CONFIRMED, marks seats BOOKED, and returns ticket data."
    },
    @{
        File = "09-manage-booking.png"
        Title = "9. Manage Booking"
        Business = "Shows support/admin booking lookup and refund entry points."
        Technical = "Supports lookup by booking ID or PNR and routes cancellation/refund through POST /api/bookings/{id}/refunds."
    },
    @{
        File = "10-operator-portal.png"
        Title = "10. Operator Schedule and Inventory Management"
        Business = "Shows the operational screen used to create schedules and update seat inventory status."
        Technical = "Exercises POST /api/schedules and PUT /api/seats/{id}; created schedules receive generated seats and fare data."
    },
    @{
        File = "11-admin-panel-audit.png"
        Title = "11. Admin Users and Audit Logs"
        Business = "Shows governance visibility for user records and audit history."
        Technical = "Exercises GET /api/users and GET /api/audit with admin actor context."
    }
)

Reset-Dir $BuildRoot
Reset-Dir $DocxRoot
New-Item -ItemType Directory -Path $MediaDir | Out-Null

$body = ""
$body += Para "MSG Ticketwave End-to-End Screenshot Walkthrough" "Title"
$body += Para "Client Demo, Project Review, and Knowledge Transfer Document" "Subtitle"
$body += Para "Generated on August 18, 2026"
$body += Para "Purpose" "Heading1"
$body += Para "This document captures the application functionality end to end using screenshots from the running MSG Ticketwave Streamlit application. Each section explains the business purpose of the screen and the technical behavior demonstrated behind it."
$body += Para "Demo Coverage" "Heading1"
$body += Table @("Area", "Covered Functionality") @(
    @("Account", "Demo actor login, registration, forgot password, profile entry points."),
    @("Customer Journey", "Search, schedule review, seat selection, passenger assignment, booking hold, checkout, payment, e-ticket."),
    @("Support", "Booking lookup and refund/cancellation entry point."),
    @("Operator", "Schedule creation and seat status management."),
    @("Admin", "User list and audit log review.")
)
$body += Para "Environment" "Heading1"
$body += Bullet "Frontend: Streamlit at http://127.0.0.1:8501."
$body += Bullet "Backend: Spring Boot API at http://localhost:18080."
$body += Bullet "Screenshots captured from the live application using a Chrome browser automation session."

$rels = "<Relationship Id=`"rIdStyle`" Type=`"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles`" Target=`"styles.xml`"/>"
$docPrId = 1
$index = 1
foreach ($item in $items) {
    $source = Join-Path $ScreenshotDir $item.File
    if (-not (Test-Path -LiteralPath $source)) {
        throw "Missing screenshot: $source"
    }
    $targetName = "image$index.png"
    Copy-Item -LiteralPath $source -Destination (Join-Path $MediaDir $targetName) -Force
    $relId = "rIdImage$index"
    $rels += "<Relationship Id=`"$relId`" Type=`"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image`" Target=`"media/$targetName`"/>"

    $body += Para $item.Title "Heading1"
    $body += Para ("Business purpose: " + $item.Business)
    $body += Para ("Technical evidence: " + $item.Technical)
    $body += ImagePara $relId $item.File $docPrId
    if ($index -lt $items.Count) {
        $body += "<w:p><w:r><w:br w:type=`"page`"/></w:r></w:p>"
    }
    $index++
    $docPrId++
}

$docXml = @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
  <w:body>
    $body
    <w:sectPr><w:pgSz w:w="15840" w:h="12240" w:orient="landscape"/><w:pgMar w:top="540" w:right="540" w:bottom="540" w:left="540" w:header="360" w:footer="360" w:gutter="0"/></w:sectPr>
  </w:body>
</w:document>
"@

Write-Utf8 (Join-Path $DocxRoot "[Content_Types].xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
  <Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
  <Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>
</Types>
"@
Write-Utf8 (Join-Path $DocxRoot "_rels/.rels") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>
</Relationships>
"@
Write-Utf8 (Join-Path $DocxRoot "word/_rels/document.xml.rels") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels</Relationships>
"@
Write-Utf8 (Join-Path $DocxRoot "word/document.xml") $docXml
Write-Utf8 (Join-Path $DocxRoot "word/styles.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/><w:rPr><w:rFonts w:ascii="Aptos" w:hAnsi="Aptos"/><w:sz w:val="21"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:qFormat/><w:rPr><w:b/><w:sz w:val="38"/><w:color w:val="17365D"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Subtitle"><w:name w:val="Subtitle"/><w:qFormat/><w:rPr><w:sz w:val="25"/><w:color w:val="5A5A5A"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:spacing w:before="120" w:after="80"/></w:pPr><w:rPr><w:b/><w:sz w:val="27"/><w:color w:val="17365D"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="ListParagraph"><w:name w:val="List Paragraph"/><w:basedOn w:val="Normal"/><w:pPr><w:ind w:left="360"/></w:pPr></w:style>
  <w:style w:type="table" w:styleId="TableGrid"><w:name w:val="Table Grid"/><w:tblPr><w:tblBorders><w:top w:val="single" w:sz="4" w:color="BFBFBF"/><w:left w:val="single" w:sz="4" w:color="BFBFBF"/><w:bottom w:val="single" w:sz="4" w:color="BFBFBF"/><w:right w:val="single" w:sz="4" w:color="BFBFBF"/><w:insideH w:val="single" w:sz="4" w:color="BFBFBF"/><w:insideV w:val="single" w:sz="4" w:color="BFBFBF"/></w:tblBorders></w:tblPr></w:style>
</w:styles>
"@
Write-Utf8 (Join-Path $DocxRoot "docProps/core.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>MSG Ticketwave End-to-End Screenshot Walkthrough</dc:title><dc:creator>Codex</dc:creator><cp:lastModifiedBy>Codex</cp:lastModifiedBy><dcterms:created xsi:type="dcterms:W3CDTF">2026-08-18T00:00:00Z</dcterms:created><dcterms:modified xsi:type="dcterms:W3CDTF">2026-08-18T00:00:00Z</dcterms:modified></cp:coreProperties>
"@
Write-Utf8 (Join-Path $DocxRoot "docProps/app.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties" xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"><Application>Codex</Application></Properties>
"@

Zip-DirectoryOpenXml $DocxRoot $DocxOut

if (Test-Path -LiteralPath $BuildRoot) {
    Remove-Item -LiteralPath $BuildRoot -Recurse -Force
}

Write-Output "Created $DocxOut"
