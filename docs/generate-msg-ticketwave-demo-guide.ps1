$ErrorActionPreference = "Stop"

$DocsDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$BuildRoot = Join-Path $DocsDir "_generated_demo_guide"
$DocxRoot = Join-Path $BuildRoot "docx"
$DocxOut = Join-Path $DocsDir "MSG_Ticketwave_End_to_End_Demo_Guide.docx"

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

function Bullet($Text) {
    return "<w:p><w:pPr><w:pStyle w:val=`"ListParagraph`"/></w:pPr><w:r><w:t xml:space=`"preserve`">- $(Xml $Text)</w:t></w:r></w:p>"
}

function Step($Number, $Text) {
    return "<w:p><w:pPr><w:pStyle w:val=`"ListParagraph`"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t xml:space=`"preserve`">$Number. </w:t></w:r><w:r><w:t xml:space=`"preserve`">$(Xml $Text)</w:t></w:r></w:p>"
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

Reset-Dir $BuildRoot
Reset-Dir $DocxRoot

$actorRows = @(
    @("Guest", "No login required", "Search schedules, inspect details, view seats and prices."),
    @("Customer", "customer / customer123", "Hold seats, add passenger details, pay, receive e-ticket."),
    @("Operator", "operator / operator123", "Create schedules, generate inventory, update seat status."),
    @("Support", "support / support123", "Find bookings by ID or PNR and process eligible refunds."),
    @("Admin", "admin / admin123", "View users, audit logs, and perform support-level refund actions.")
)

$storyRows = @(
    @("US1", "Search routes/events", "Implemented with public catalog search by type, date, origin, destination, venue, price, and seat class."),
    @("US2", "Account and passengers", "Implemented with registration/login and passenger capture or seeded passengers during booking."),
    @("US3", "Seat selection and pricing", "Implemented with seat map, availability status, class, price modifier, display price, and booking hold."),
    @("US4", "Payment and e-ticket", "Implemented as demo payment confirmation and e-ticket response; real payment gateway is a future integration."),
    @("US5", "Cancellation/reschedule/refund", "Cancellation/refund implemented by policy; reschedule is demonstrated as cancel and rebook."),
    @("US6", "Operator schedules/inventory/fares", "Implemented through schedule creation, generated seats, seat status updates, and base fare."),
    @("US7", "Support lookup and refunds", "Implemented through booking ID/PNR lookup and support/admin refund workflow."),
    @("US8", "Admin users, partners, audit logs", "Users and audit logs implemented; partners are represented by route operators in the current model.")
)

$apiRows = @(
    @("Discovery", "GET /api/search; GET /api/schedules/{id}; GET /api/schedules/{id}/seats", "Search, schedule details, and seat map load."),
    @("Identity", "POST /api/register; POST /api/login", "User registration and demo-token authentication."),
    @("Booking", "POST /api/bookings", "Creates booking, PNR, booking items, and held seats."),
    @("Payment", "POST /api/bookings/{id}/payments; PUT /api/bookings/{id}/confirm", "Confirms booking, books seats, records payment, returns ticket."),
    @("Manage Booking", "GET /api/bookings/{id}; GET /api/bookings/pnr/{pnr}; POST /api/bookings/{id}/refunds", "Lookup, cancellation, and refund."),
    @("Operator", "POST /api/schedules; PUT /api/seats/{id}", "Inventory setup and seat status management."),
    @("Admin", "GET /api/users; GET /api/users/{id}; GET /api/audit", "User management visibility and audit trail.")
)

$dataRows = @(
    @("Search", "Route, Schedule, Seat", "Reads active schedules and available seat counts; releases expired holds lazily."),
    @("Hold", "Booking, BookingItem, Passenger, Seat", "Creates INITIATED booking, assigns passengers, marks selected seats HELD."),
    @("Payment", "Payment, Booking, Seat, AuditLog", "Records SUCCESS payment, marks booking CONFIRMED, marks seats BOOKED, writes audit."),
    @("Refund", "Refund, Booking, Seat, AuditLog", "Creates refund, marks booking CANCELLED, releases seats AVAILABLE, writes audit."),
    @("Admin", "User, AuditLog", "Reads account and audit evidence for review.")
)

$demoScriptRows = @(
    @("1", "Open Streamlit frontend and backend Swagger UI.", "Show the system is API-backed and demo-ready."),
    @("2", "Run guest search for a flight, train, bus, or event.", "Business value: users can discover inventory without logging in."),
    @("3", "Load schedule details and seat map.", "Business value: transparent availability and pricing."),
    @("4", "Select one or more available seats.", "Technical note: selected seats must be AVAILABLE and belong to the selected schedule."),
    @("5", "Enter seeded or new passenger details.", "Business value: repeat customer and multi-passenger booking support."),
    @("6", "Hold selected seats.", "Technical note: booking starts as INITIATED and seats become HELD for about 10 minutes."),
    @("7", "Submit demo payment with exact booking amount.", "Business value: payment completes the purchase and produces ticket details."),
    @("8", "Show e-ticket details with PNR, route/venue, travel time, passenger, seat, amount, and currency.", "Business value: customer receives confirmation evidence."),
    @("9", "Use Manage Booking to look up by booking ID or PNR.", "Business value: support can retrieve customer bookings quickly."),
    @("10", "Process a support/admin refund for an eligible confirmed booking.", "Technical note: refund policy calculates 90%, 50%, or 0% based on departure time."),
    @("11", "Switch to Operator Portal and create/update schedule inventory.", "Business value: operations can load and control inventory."),
    @("12", "Switch to Admin Panel and view users/audit logs.", "Business value: governance and traceability are available.")
)

$body = ""
$body += Para "MSG Ticketwave End-to-End Demo Guide" "Title"
$body += Para "Business-Friendly and Technical Walkthrough" "Subtitle"
$body += Para "Generated on August 18, 2026"
$body += Para "1. Document Objective" "Heading1"
$body += Para "This document explains the complete end-to-end flow of MSG Ticketwave for client demonstrations, project reviews, knowledge transfer sessions, and stakeholder presentations. It combines business context with implementation details so both non-technical and technical audiences can understand what the application does, how it works, and how to demonstrate it confidently."
$body += Para "2. Executive Overview" "Heading1"
$body += Para "MSG Ticketwave is a capstone ticket booking application for flights, buses, trains, and events. It allows guests to discover schedules, customers to select seats and complete demo payments, support teams to look up bookings and process refunds, operators to manage inventory, and admins to review users and audit logs."
$body += Bullet "Frontend: Streamlit demo console for business walkthroughs."
$body += Bullet "Backend: Java 21 Spring Boot REST API with layered services."
$body += Bullet "Database: H2 local database using JPA entities and deterministic seed data."
$body += Bullet "Quality: JUnit/MockMvc service and API tests with JaCoCo coverage configuration."
$body += Para "3. Demo Audience and Positioning" "Heading1"
$body += Table @("Audience", "What to Emphasize") @(
    @("Client stakeholders", "End-to-end business journey, user roles, policy handling, and operational visibility."),
    @("Project reviewers", "Traceability to user stories, implemented scope, tests, and known limitations."),
    @("Technical reviewers", "REST APIs, service-layer rules, database state transitions, and extensibility points."),
    @("Knowledge transfer participants", "How to run the system, demo sequence, seeded credentials, and troubleshooting context.")
)
$body += Para "4. User Roles and Demo Credentials" "Heading1"
$body += Table @("Role", "Credential", "Demo Responsibility") $actorRows
$body += Para "5. End-to-End Business Flow" "Heading1"
$body += Step 1 "Guest searches routes or events by date, location, venue, price, and seat class."
$body += Step 2 "Guest or customer reviews schedule details, available seats, class, and display price."
$body += Step 3 "Customer selects seats and enters passenger details."
$body += Step 4 "System creates a booking hold, generates a PNR, and reserves the selected seats temporarily."
$body += Step 5 "Customer submits demo payment for the exact amount."
$body += Step 6 "System confirms the booking, books the seats, records payment, and returns e-ticket details."
$body += Step 7 "Support or admin looks up the booking by ID or PNR."
$body += Step 8 "Support or admin processes cancellation and refund according to policy."
$body += Step 9 "Operator manages schedule inventory and fare data."
$body += Step 10 "Admin reviews users and audit logs for governance."
$body += Para "6. Demo Script" "Heading1"
$body += Table @("Step", "Presenter Action", "Message to Audience") $demoScriptRows
$body += Para "7. Technical Architecture" "Heading1"
$body += Para "The application follows a layered architecture: Streamlit frontend -> Spring Boot REST controllers -> service layer -> Spring Data JPA repositories -> H2 database. DTOs define API request and response shapes, services enforce business rules, repositories provide persistence, and controllers expose the HTTP surface."
$body += Bullet "CatalogController handles search, schedule details, seats, schedule creation, and seat updates."
$body += Bullet "BookingController handles booking holds, booking lookup, payment confirmation, ticket generation, and refunds."
$body += Bullet "UserAdminController handles registration, login, profile, roles, user administration, and audit retrieval."
$body += Bullet "CatalogService, BookingService, and UserService contain the main business behavior."
$body += Para "8. API and Workflow Mapping" "Heading1"
$body += Table @("Workflow", "Endpoints", "Purpose") $apiRows
$body += Para "9. Data State Transitions" "Heading1"
$body += Table @("Workflow", "Primary Tables", "State Change") $dataRows
$body += Para "10. User Story Coverage" "Heading1"
$body += Table @("Story", "Capability", "Demo Status") $storyRows
$body += Para "11. Business Rules to Explain During Demo" "Heading1"
$body += Bullet "Search returns active schedules only and validates price range."
$body += Bullet "Seat holds expire after approximately 10 minutes and are released lazily by catalog or booking operations."
$body += Bullet "A booking requires at least one passenger-seat assignment and cannot include the same seat twice."
$body += Bullet "Payment amount must exactly match booking total."
$body += Bullet "Duplicate successful payment calls are idempotent and return the existing confirmed ticket."
$body += Bullet "Refunds require SUPPORT or ADMIN and only apply to confirmed bookings with a successful payment."
$body += Bullet "Refund policy is 90% more than 24 hours before departure, 50% from 2 to 24 hours, and 0% less than 2 hours before departure."
$body += Para "12. Frontend Walkthrough" "Heading1"
$body += Bullet "Search & Discovery: enter filters, search schedules, and load details."
$body += Bullet "Schedule Results: compare operator, route/venue, departure, fare, and available seats."
$body += Bullet "Seat Map & Selection: view seat class, price, and availability; select available seats."
$body += Bullet "Passenger Details: use seeded passengers or enter new passenger information."
$body += Bullet "Checkout & Payment: confirm exact demo payment and show generated e-ticket."
$body += Bullet "Manage Booking: search booking by ID/PNR and process refund with support/admin actor."
$body += Bullet "Operator Portal: create schedules and update seat inventory status."
$body += Bullet "Admin Panel: list users and audit logs."
$body += Para "13. Backend and Database Walkthrough" "Heading1"
$body += Bullet "Controllers expose REST endpoints and validate request structure."
$body += Bullet "Services enforce rules such as active schedule validation, seat availability, hold expiry, payment amount matching, and refund eligibility."
$body += Bullet "JPA repositories persist User, Passenger, Route, Schedule, Seat, Booking, Payment, Refund, and AuditLog records."
$body += Bullet "Seed data includes admin, operator, support, and customer users; sample passengers; four route types; dated schedules; and 20 seats per schedule."
$body += Para "14. Test and Review Evidence" "Heading1"
$body += Para "Existing test evidence reports 21 TicketWave service/API tests with 0 failures, 0 errors, and 0 skipped tests. The Maven build includes JaCoCo reporting and an 80% minimum service line coverage rule."
$body += Bullet "Covered positive paths: seed data, search, seat availability, booking hold, payment confirmation, e-ticket response, refunds, operator catalog actions, and admin/support lookup."
$body += Bullet "Covered negative paths: unavailable seats, duplicate seat selections, invalid payment amount, invalid refund state, invalid price range, and unauthorized role access."
$body += Para "15. Recommended Demo Flow Timing" "Heading1"
$body += Table @("Section", "Approximate Time", "Notes") @(
    @("Business overview", "2 minutes", "Explain problem, actors, and value proposition."),
    @("Customer purchase journey", "8-10 minutes", "Search, seat map, passenger details, hold, payment, e-ticket."),
    @("Support and refund journey", "4-5 minutes", "Lookup by PNR/ID and process refund."),
    @("Operator/admin journey", "4-5 minutes", "Inventory controls, user list, audit logs."),
    @("Technical walkthrough", "5-8 minutes", "Architecture, endpoints, database transitions, tests."),
    @("Q&A", "Open", "Discuss limitations and next steps.")
)
$body += Para "16. Known Limitations and Talking Points" "Heading1"
$body += Bullet "Authentication uses demo tokens and actor headers; production security would use a hardened identity provider, JWT/OAuth, password policies, and secure session handling."
$body += Bullet "Payment is simulated; production rollout would integrate a real payment gateway with authorization, capture, settlement, reversals, and reconciliation."
$body += Bullet "H2 is used for local demo persistence; production would use PostgreSQL, MySQL, Oracle, or another managed database."
$body += Bullet "Distributed seat locking is not implemented; production scaling would require stronger concurrency controls and possibly reservation queues."
$body += Bullet "Reschedule is represented as cancel and rebook; a dedicated reschedule endpoint can be added."
$body += Bullet "Partner management is represented by route operator data; a separate partner entity can be added for richer partner onboarding and contracts."
$body += Para "17. Suggested Stakeholder Closing" "Heading1"
$body += Para "The MSG Ticketwave demo shows a complete local booking lifecycle from discovery through ticketing and post-booking support. It demonstrates the core functional scope, role-based workflows, data persistence, business rule enforcement, and auditability expected in a ticketing platform, while clearly identifying production hardening areas for future phases."
$body += Para "18. Run Reference" "Heading1"
$body += Para "Backend command: cd backend; mvn spring-boot:run"
$body += Para "Frontend command: cd frontend; streamlit run app.py"
$body += Para "Default URLs: Backend API http://localhost:18080, Swagger UI http://localhost:18080/swagger-ui.html, Streamlit http://localhost:8501."

$docXml = @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $body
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
  <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:spacing w:before="240" w:after="80"/></w:pPr><w:rPr><w:b/><w:sz w:val="30"/><w:color w:val="17365D"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="ListParagraph"><w:name w:val="List Paragraph"/><w:basedOn w:val="Normal"/><w:pPr><w:ind w:left="360"/></w:pPr></w:style>
  <w:style w:type="table" w:styleId="TableGrid"><w:name w:val="Table Grid"/><w:tblPr><w:tblBorders><w:top w:val="single" w:sz="4" w:color="BFBFBF"/><w:left w:val="single" w:sz="4" w:color="BFBFBF"/><w:bottom w:val="single" w:sz="4" w:color="BFBFBF"/><w:right w:val="single" w:sz="4" w:color="BFBFBF"/><w:insideH w:val="single" w:sz="4" w:color="BFBFBF"/><w:insideV w:val="single" w:sz="4" w:color="BFBFBF"/></w:tblBorders></w:tblPr></w:style>
</w:styles>
"@
Write-Utf8 (Join-Path $DocxRoot "docProps/core.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>MSG Ticketwave End-to-End Demo Guide</dc:title><dc:creator>Codex</dc:creator><cp:lastModifiedBy>Codex</cp:lastModifiedBy><dcterms:created xsi:type="dcterms:W3CDTF">2026-08-18T00:00:00Z</dcterms:created><dcterms:modified xsi:type="dcterms:W3CDTF">2026-08-18T00:00:00Z</dcterms:modified></cp:coreProperties>
"@
Write-Utf8 (Join-Path $DocxRoot "docProps/app.xml") @"
<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties" xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"><Application>Codex</Application></Properties>
"@

Add-Type -AssemblyName System.IO.Compression.FileSystem
if (Test-Path -LiteralPath $DocxOut) { Remove-Item -LiteralPath $DocxOut -Force }
[System.IO.Compression.ZipFile]::CreateFromDirectory($DocxRoot, $DocxOut)

if (Test-Path -LiteralPath $BuildRoot) {
    Remove-Item -LiteralPath $BuildRoot -Recurse -Force
}

Write-Output "Created $DocxOut"
