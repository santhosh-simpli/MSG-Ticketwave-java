$ErrorActionPreference = "Stop"

$DocsDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$Workspace = Split-Path -Parent $DocsDir
$BuildRoot = Join-Path $DocsDir "_generated_office"
$DocxRoot = Join-Path $BuildRoot "docx"
$PptxRoot = Join-Path $BuildRoot "pptx"
$DocxOut = Join-Path $DocsDir "MSG_Ticketwave_Project_Documentation.docx"
$PptxOut = Join-Path $DocsDir "MSG_Ticketwave_Project_Presentation.pptx"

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

function Xml($Value) {
    return [System.Security.SecurityElement]::Escape([string]$Value)
}

function Para($Text, $Style = $null) {
    $styleXml = ""
    if ($Style) { $styleXml = "<w:pPr><w:pStyle w:val=`"$Style`"/></w:pPr>" }
    return "<w:p>$styleXml<w:r><w:t xml:space=`"preserve`">$(Xml $Text)</w:t></w:r></w:p>"
}

function Bullet($Text, $Level = 0) {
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

function SlideText($Text, $Size = 2200, $Bold = $false) {
    $boldXml = ""
    if ($Bold) { $boldXml = " b=`"1`"" }
    return "<a:p><a:r><a:rPr lang=`"en-US`" sz=`"$Size`"$boldXml/><a:t>$(Xml $Text)</a:t></a:r><a:endParaRPr lang=`"en-US`" sz=`"$Size`"/></a:p>"
}

function TextBox($Id, $Name, $X, $Y, $Cx, $Cy, $Paragraphs, $Fill = $null) {
    $fillXml = "<a:noFill/>"
    if ($Fill) { $fillXml = "<a:solidFill><a:srgbClr val=`"$Fill`"/></a:solidFill>" }
    return @"
<p:sp>
  <p:nvSpPr><p:cNvPr id="$Id" name="$(Xml $Name)"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
  <p:spPr><a:xfrm><a:off x="$X" y="$Y"/><a:ext cx="$Cx" cy="$Cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom>$fillXml<a:ln><a:noFill/></a:ln></p:spPr>
  <p:txBody><a:bodyPr wrap="square" lIns="120000" tIns="80000" rIns="120000" bIns="80000"/><a:lstStyle/>$Paragraphs</p:txBody>
</p:sp>
"@
}

$storyRows = @(
    @("US1", "Guest", "Search by route/event, date, location, venue, price, and seat class.", "Implemented: search, schedule details, seats."),
    @("US2", "Registered User", "Create account, login, save passengers during booking.", "Implemented: registration/login and passenger records."),
    @("US3", "Customer", "Select seats and view live availability/prices.", "Implemented: seat map, holds, display price."),
    @("US4", "Customer", "Pay securely and receive e-tickets.", "Implemented as demo payment with ticket response; real gateway out of scope."),
    @("US5", "Customer", "Cancel/reschedule within policy and get refunds.", "Cancellation/refund implemented; reschedule is handled by cancel/rebook workflow, not a dedicated endpoint."),
    @("US6", "Operator", "Load schedules/inventory and manage fares.", "Implemented: create schedules and update seat status; fare captured as base fare."),
    @("US7", "Support", "Look up bookings and process changes/refunds.", "Implemented: booking lookup and refund processing."),
    @("US8", "Admin", "Manage users, partners, and audit logs.", "Implemented: users and audit logs; partners map to route operators, no separate partner entity.")
)

$apiRows = @(
    @("GET", "/api/search", "Search active schedules."),
    @("GET", "/api/schedules/{id}", "Get schedule details."),
    @("GET", "/api/schedules/{id}/seats", "Get seat availability and prices."),
    @("POST", "/api/register", "Register a user."),
    @("POST", "/api/login", "Authenticate and receive demo token."),
    @("POST", "/api/bookings", "Create booking hold."),
    @("POST", "/api/bookings/{id}/payments", "Record demo payment and generate ticket."),
    @("POST", "/api/bookings/{id}/refunds", "Cancel and refund booking."),
    @("POST", "/api/schedules", "Create operator schedule."),
    @("PUT", "/api/seats/{id}", "Update seat inventory status."),
    @("GET", "/api/users", "Admin user list."),
    @("GET", "/api/audit", "Admin audit logs.")
)

$entityRows = @(
    @("User", "Accounts, role, credentials, profile status."),
    @("Passenger", "Saved passenger profiles tied to customers."),
    @("Route", "Flight, bus, train, and event route/operator data."),
    @("Schedule", "Dated inventory with fare, currency, and status."),
    @("Seat", "Availability, class, modifier price, and hold expiry."),
    @("Booking / BookingItem", "PNR, status, total, passengers and selected seats."),
    @("Payment", "Demo successful payment record."),
    @("Refund", "Refund amount and policy code."),
    @("AuditLog", "Registration, payment, refund, and admin evidence.")
)

Reset-Dir $BuildRoot
Reset-Dir $DocxRoot
Reset-Dir $PptxRoot

$docBody = ""
$docBody += Para "MSG Ticketwave Project Documentation" "Title"
$docBody += Para "Capstone Ticket Booking System" "Subtitle"
$docBody += Para "Generated on August 18, 2026" $null
$docBody += Para "1. Executive Summary" "Heading1"
$docBody += Para "MSG Ticketwave is a full-stack capstone ticket booking platform for flights, buses, trains, and events. The project demonstrates route discovery, account access, seat availability, booking holds, demo payment confirmation, e-ticket generation, refund handling, operator inventory management, support workflows, and administrative audit visibility."
$docBody += Para "2. Objectives" "Heading1"
$docBody += Bullet "Provide a searchable catalog of routes, schedules, events, prices, and seat inventory."
$docBody += Bullet "Support customer booking from seat selection through payment and ticket generation."
$docBody += Bullet "Provide refund and cancellation policy handling for support and admin actors."
$docBody += Bullet "Demonstrate operator inventory controls and administrative user/audit features."
$docBody += Para "3. Technology Stack" "Heading1"
$docBody += Table @("Layer", "Technology") @(
    @("Backend", "Java 21, Spring Boot 3.3.5, Spring Web, Spring Data JPA, Bean Validation"),
    @("Database", "H2 embedded file database for local capstone/demo execution"),
    @("API Documentation", "springdoc OpenAPI / Swagger UI"),
    @("Frontend", "Python Streamlit UI consuming REST APIs"),
    @("Testing", "JUnit 5, Spring Boot Test, MockMvc, AssertJ, JaCoCo")
)
$docBody += Para "4. Architecture" "Heading1"
$docBody += Para "The application uses a layered architecture. Streamlit renders the demo console and calls the Spring Boot REST API. Controllers translate HTTP requests into DTOs. Service classes contain business rules for catalog, booking, payment, refund, and user workflows. Repositories persist JPA entities to H2. Deterministic seed data supports repeatable demonstrations."
$docBody += Para "Architecture flow: Streamlit Frontend -> Spring Boot Controllers -> Service Layer -> Spring Data JPA Repositories -> H2 Database."
$docBody += Para "5. Functional Scope" "Heading1"
$docBody += Table @("Story", "Role", "Requirement", "Implementation Status") $storyRows
$docBody += Para "6. Core Modules" "Heading1"
$docBody += Para "Search and Catalog" "Heading2"
$docBody += Bullet "Filters active schedules by route type, origin, destination, venue, departure date, price range, and seat class."
$docBody += Bullet "Returns route details, fare, currency, available seat count, and lowest display price."
$docBody += Para "Accounts and Roles" "Heading2"
$docBody += Bullet "Supports registration and login with demo tokens."
$docBody += Bullet "Seeded demo roles include ADMIN, OPERATOR, SUPPORT, and CUSTOMER."
$docBody += Para "Booking and Seats" "Heading2"
$docBody += Bullet "Creates 10-minute holds for available seats."
$docBody += Bullet "Generates PNR values with TW prefix and calculates total from base fare plus seat modifiers."
$docBody += Para "Payment and Ticketing" "Heading2"
$docBody += Bullet "Demo payment marks booking as CONFIRMED and seats as BOOKED."
$docBody += Bullet "Ticket response includes PNR, route/venue, times, passengers, seats, amount, and currency."
$docBody += Para "Cancellation and Refunds" "Heading2"
$docBody += Bullet "Support/admin refunds confirmed bookings and releases booked seats."
$docBody += Bullet "Refund policy: 90% more than 24 hours before departure, 50% between 2 and 24 hours, and 0% less than 2 hours."
$docBody += Para "Operator and Admin" "Heading2"
$docBody += Bullet "Operator workflow creates schedules and updates seat status."
$docBody += Bullet "Admin workflow lists users and audit logs."
$docBody += Para "7. REST API Summary" "Heading1"
$docBody += Table @("Method", "Endpoint", "Purpose") $apiRows
$docBody += Para "8. Database Design" "Heading1"
$docBody += Table @("Entity", "Purpose") $entityRows
$docBody += Para "9. Frontend Screens" "Heading1"
$docBody += Bullet "Search & Discovery: route/event filters and schedule results."
$docBody += Bullet "Seat Map & Selection: current seat status, class, and display price."
$docBody += Bullet "Passenger Details: seeded or new passenger assignment."
$docBody += Bullet "Checkout & Payment: demo payment and e-ticket display."
$docBody += Bullet "Manage Booking: lookup by booking ID/PNR and refund workflow."
$docBody += Bullet "Operator Portal: schedule creation and seat status update."
$docBody += Bullet "Admin Panel: user list and audit log views."
$docBody += Para "10. Security and Access Control" "Heading1"
$docBody += Bullet "Authentication uses demo tokens and actor headers for local capstone workflows."
$docBody += Bullet "Admin APIs enforce admin role checks."
$docBody += Bullet "Refund processing requires SUPPORT or ADMIN."
$docBody += Bullet "Booking lookup with actor context is restricted to owner, support, or admin."
$docBody += Para "11. Testing and Quality" "Heading1"
$docBody += Para "The test evidence in the project reports 21 TicketWave service/API tests executed with 0 failures, 0 errors, and 0 skipped tests. The backend Maven build is configured with JaCoCo reporting and an 80% minimum line coverage rule for service classes."
$docBody += Bullet "Positive tests cover deterministic seed data, search, booking holds, payment confirmation, refund policies, support/admin lookup, and catalog operations."
$docBody += Bullet "Negative tests cover unavailable seats, duplicate seats, invalid price range, invalid payment amount, unauthorized access, and invalid refund states."
$docBody += Para "12. Assumptions and Limitations" "Heading1"
$docBody += Bullet "Payment is simulated; no real card, UPI, settlement, chargeback, or gateway integration is implemented."
$docBody += Bullet "Authentication is suitable for demonstration only and is not production JWT/OAuth security."
$docBody += Bullet "H2 is used for local persistence and is not a production deployment database."
$docBody += Bullet "Dedicated rescheduling and separate partner-management entities are not implemented; they are represented through cancel/rebook and route operator data."
$docBody += Para "13. Run Instructions" "Heading1"
$docBody += Para "Backend: cd backend; mvn spring-boot:run"
$docBody += Para "Frontend: cd frontend; python -m venv .venv; install requirements; streamlit run app.py"
$docBody += Para "Local URLs: Backend API http://localhost:18080, Swagger UI http://localhost:18080/swagger-ui.html, Streamlit http://localhost:8501."
$docBody += Para "14. Conclusion" "Heading1"
$docBody += Para "MSG Ticketwave implements the main capstone booking lifecycle from discovery through ticketing and refunds, with operational and administrative support workflows. The current implementation is a complete local demo platform with clear production extension points for hardened authentication, payment gateway integration, notifications, distributed seat locking, partner management, and production database deployment."

$docXml = @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $docBody
    <w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:pgMar w:top="720" w:right="720" w:bottom="720" w:left="720" w:header="720" w:footer="720" w:gutter="0"/></w:sectPr>
  </w:body>
</w:document>
"@

Write-Utf8 (Join-Path $DocxRoot "[Content_Types].xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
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
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>
"@
Write-Utf8 (Join-Path $DocxRoot "word/document.xml") $docXml
Write-Utf8 (Join-Path $DocxRoot "word/styles.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/><w:rPr><w:rFonts w:ascii="Aptos" w:hAnsi="Aptos"/><w:sz w:val="22"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:qFormat/><w:rPr><w:b/><w:sz w:val="44"/><w:color w:val="17365D"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Subtitle"><w:name w:val="Subtitle"/><w:qFormat/><w:rPr><w:sz w:val="28"/><w:color w:val="5A5A5A"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:rPr><w:b/><w:sz w:val="30"/><w:color w:val="17365D"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:rPr><w:b/><w:sz w:val="25"/><w:color w:val="2F5496"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="ListParagraph"><w:name w:val="List Paragraph"/><w:basedOn w:val="Normal"/><w:pPr><w:ind w:left="720"/></w:pPr></w:style>
  <w:style w:type="table" w:styleId="TableGrid"><w:name w:val="Table Grid"/><w:tblPr><w:tblBorders><w:top w:val="single" w:sz="4" w:color="BFBFBF"/><w:left w:val="single" w:sz="4" w:color="BFBFBF"/><w:bottom w:val="single" w:sz="4" w:color="BFBFBF"/><w:right w:val="single" w:sz="4" w:color="BFBFBF"/><w:insideH w:val="single" w:sz="4" w:color="BFBFBF"/><w:insideV w:val="single" w:sz="4" w:color="BFBFBF"/></w:tblBorders></w:tblPr></w:style>
</w:styles>
"@
Write-Utf8 (Join-Path $DocxRoot "word/numbering.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"/>
"@
Write-Utf8 (Join-Path $DocxRoot "docProps/core.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>MSG Ticketwave Project Documentation</dc:title><dc:creator>Codex</dc:creator><cp:lastModifiedBy>Codex</cp:lastModifiedBy><dcterms:created xsi:type="dcterms:W3CDTF">2026-08-18T00:00:00Z</dcterms:created><dcterms:modified xsi:type="dcterms:W3CDTF">2026-08-18T00:00:00Z</dcterms:modified></cp:coreProperties>
"@
Write-Utf8 (Join-Path $DocxRoot "docProps/app.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties" xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"><Application>Codex</Application></Properties>
"@

Add-Type -AssemblyName System.IO.Compression.FileSystem
if (Test-Path -LiteralPath $DocxOut) { Remove-Item -LiteralPath $DocxOut -Force }
[System.IO.Compression.ZipFile]::CreateFromDirectory($DocxRoot, $DocxOut)

$slides = @(
    @{ Title = "MSG Ticketwave"; Bullets = @("Capstone ticket booking platform for flights, buses, trains, and events", "Java Spring Boot REST API, H2 database, and Streamlit frontend", "Covers search, booking, payments, refunds, operator, support, and admin workflows") },
    @{ Title = "Problem Statement"; Bullets = @("Customers need a single flow to discover travel/event options, compare prices, select seats, and receive tickets", "Operations teams need schedule and seat inventory controls", "Support and admins need booking lookup, refund handling, and audit visibility") },
    @{ Title = "Solution Overview"; Bullets = @("Search active schedules by type, date, route, venue, class, and price", "Hold seats for multiple passengers with PNR generation", "Confirm demo payment and issue e-ticket response", "Cancel confirmed bookings and calculate refunds by policy") },
    @{ Title = "Architecture"; Bullets = @("Streamlit UI calls Spring Boot REST controllers", "Service layer enforces booking, payment, refund, catalog, and user rules", "Spring Data JPA persists entities to embedded H2", "Swagger UI documents local REST endpoints") },
    @{ Title = "User Stories"; Bullets = @("US1-US4: guest search, account creation, seat selection, payment, and e-ticket", "US5-US7: cancellation, support lookup, and refund processing", "US6-US8: operator schedule/inventory controls plus admin user and audit views") },
    @{ Title = "Customer Journey"; Bullets = @("Search schedules and load seat map", "Select available seats and assign passengers", "Create booking hold with 10-minute expiry", "Submit demo payment and receive e-ticket") },
    @{ Title = "Operations"; Bullets = @("Operators create schedules from existing route definitions", "New schedules receive generated seat inventory", "Seat status can be updated to AVAILABLE, HELD, BOOKED, or BLOCKED", "Base fare and seat modifiers drive visible prices") },
    @{ Title = "Support And Admin"; Bullets = @("Support/admin can look up bookings by booking ID or PNR", "Refund processing cancels booking and releases seats", "Admins can list users and view audit logs", "Audit records track registration, payment success, and refunds") },
    @{ Title = "Data Model"; Bullets = @("User, Passenger, Route, Schedule, Seat", "Booking and BookingItem capture PNR, passengers, seats, totals, and status", "Payment and Refund record financial workflow", "AuditLog records operational evidence") },
    @{ Title = "Testing Evidence"; Bullets = @("21 TicketWave service/API tests executed", "0 failures, 0 errors, 0 skipped", "JaCoCo configured with 80% service line coverage threshold", "Tests cover positive and negative booking lifecycle paths") },
    @{ Title = "Known Limitations"; Bullets = @("Demo-token authentication only; production OAuth/JWT not implemented", "Payment gateway is simulated", "H2 database is local-demo storage", "Dedicated reschedule and separate partner entity are future extensions") },
    @{ Title = "Next Steps"; Bullets = @("Add production authentication and authorization", "Integrate payment gateway and ticket PDF/email delivery", "Add distributed seat locking for scale", "Add partner management entity and dedicated reschedule workflow") }
)

$slideCount = $slides.Count
$slideOverrides = ""
for ($i=1; $i -le $slideCount; $i++) {
    $slideOverrides += "  <Override PartName=`"/ppt/slides/slide$i.xml`" ContentType=`"application/vnd.openxmlformats-officedocument.presentationml.slide+xml`"/>`n"
}
Write-Utf8 (Join-Path $PptxRoot "[Content_Types].xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
$slideOverrides
  <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
  <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
  <Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>
  <Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
  <Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>
</Types>
"@
Write-Utf8 (Join-Path $PptxRoot "_rels/.rels") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>
</Relationships>
"@
$sldIds = ""
$rels = ""
for ($i=1; $i -le $slideCount; $i++) {
    $id = 255 + $i
    $sldIds += "<p:sldId id=`"$id`" r:id=`"rId$i`"/>"
    $rels += "<Relationship Id=`"rId$i`" Type=`"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide`" Target=`"slides/slide$i.xml`"/>"
}
Write-Utf8 (Join-Path $PptxRoot "ppt/presentation.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rIdMaster"/></p:sldMasterIdLst>
  <p:sldIdLst>$sldIds</p:sldIdLst>
  <p:sldSz cx="12192000" cy="6858000" type="wide"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>
"@
Write-Utf8 (Join-Path $PptxRoot "ppt/_rels/presentation.xml.rels") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels<Relationship Id="rIdMaster" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/></Relationships>
"@
Write-Utf8 (Join-Path $PptxRoot "ppt/slideMasters/slideMaster1.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld>
  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
  <p:txStyles><p:titleStyle/><p:bodyStyle/><p:otherStyle/></p:txStyles>
</p:sldMaster>
"@
Write-Utf8 (Join-Path $PptxRoot "ppt/slideMasters/_rels/slideMaster1.xml.rels") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/></Relationships>
"@
Write-Utf8 (Join-Path $PptxRoot "ppt/slideLayouts/slideLayout1.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank" preserve="1">
  <p:cSld name="Blank"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld>
  <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
</p:sldLayout>
"@
Write-Utf8 (Join-Path $PptxRoot "ppt/slideLayouts/_rels/slideLayout1.xml.rels") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/></Relationships>
"@
Write-Utf8 (Join-Path $PptxRoot "ppt/theme/theme1.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="MSG Ticketwave">
  <a:themeElements>
    <a:clrScheme name="Ticketwave"><a:dk1><a:srgbClr val="1F2937"/></a:dk1><a:lt1><a:srgbClr val="FFFFFF"/></a:lt1><a:dk2><a:srgbClr val="17365D"/></a:dk2><a:lt2><a:srgbClr val="F7F9FC"/></a:lt2><a:accent1><a:srgbClr val="17365D"/></a:accent1><a:accent2><a:srgbClr val="2F855A"/></a:accent2><a:accent3><a:srgbClr val="B7791F"/></a:accent3><a:accent4><a:srgbClr val="2B6CB0"/></a:accent4><a:accent5><a:srgbClr val="C53030"/></a:accent5><a:accent6><a:srgbClr val="4A5568"/></a:accent6><a:hlink><a:srgbClr val="2B6CB0"/></a:hlink><a:folHlink><a:srgbClr val="805AD5"/></a:folHlink></a:clrScheme>
    <a:fontScheme name="Aptos"><a:majorFont><a:latin typeface="Aptos Display"/></a:majorFont><a:minorFont><a:latin typeface="Aptos"/></a:minorFont></a:fontScheme>
    <a:fmtScheme name="Ticketwave"><a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme>
  </a:themeElements>
</a:theme>
"@
Write-Utf8 (Join-Path $PptxRoot "docProps/core.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>MSG Ticketwave Project Presentation</dc:title><dc:creator>Codex</dc:creator><cp:lastModifiedBy>Codex</cp:lastModifiedBy><dcterms:created xsi:type="dcterms:W3CDTF">2026-08-18T00:00:00Z</dcterms:created><dcterms:modified xsi:type="dcterms:W3CDTF">2026-08-18T00:00:00Z</dcterms:modified></cp:coreProperties>
"@
Write-Utf8 (Join-Path $PptxRoot "docProps/app.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties" xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"><Application>Codex</Application><PresentationFormat>On-screen Show (16:9)</PresentationFormat><Slides>$slideCount</Slides></Properties>
"@

for ($i=0; $i -lt $slideCount; $i++) {
    $slide = $slides[$i]
    $num = $i + 1
    $title = SlideText $slide.Title 3600 $true
    $body = ""
    foreach ($b in $slide.Bullets) {
        $body += "<a:p><a:pPr marL=`"342900`" indent=`"-228600`"><a:buChar char=`"&#8226;`"/></a:pPr><a:r><a:rPr lang=`"en-US`" sz=`"2200`"/><a:t>$(Xml $b)</a:t></a:r></a:p>"
    }
    $footer = SlideText "MSG Ticketwave | $num" 1100 $false
    $slideXml = @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg><p:bgPr><a:solidFill><a:srgbClr val="F7F9FC"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
      $(TextBox 2 "Title" 520000 360000 11100000 900000 $title)
      $(TextBox 3 "Accent" 520000 1250000 11100000 90000 "" "17365D")
      $(TextBox 4 "Body" 820000 1650000 10400000 4200000 $body)
      $(TextBox 5 "Footer" 520000 6250000 11100000 260000 $footer)
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
</p:sld>
"@
    Write-Utf8 (Join-Path $PptxRoot "ppt/slides/slide$num.xml") $slideXml
    Write-Utf8 (Join-Path $PptxRoot "ppt/slides/_rels/slide$num.xml.rels") "<?xml version=`"1.0`" encoding=`"UTF-8`" standalone=`"yes`"?><Relationships xmlns=`"http://schemas.openxmlformats.org/package/2006/relationships`"><Relationship Id=`"rIdLayout`" Type=`"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout`" Target=`"../slideLayouts/slideLayout1.xml`"/></Relationships>"
}

if (Test-Path -LiteralPath $PptxOut) { Remove-Item -LiteralPath $PptxOut -Force }
[System.IO.Compression.ZipFile]::CreateFromDirectory($PptxRoot, $PptxOut)

if (Test-Path -LiteralPath $BuildRoot) {
    Remove-Item -LiteralPath $BuildRoot -Recurse -Force
}

Write-Output "Created $DocxOut"
Write-Output "Created $PptxOut"
