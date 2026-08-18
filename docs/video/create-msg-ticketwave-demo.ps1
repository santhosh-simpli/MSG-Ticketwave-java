$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$DocsDir = Split-Path -Parent $ScriptDir
$ScreenshotsDir = Join-Path $DocsDir "screenshots/end-to-end"
$AudioOut = Join-Path $ScriptDir "msg-ticketwave-demo-narration.wav"
$ManifestOut = Join-Path $ScriptDir "msg-ticketwave-demo-manifest.json"
$HtmlOut = Join-Path $ScriptDir "msg-ticketwave-demo-render.html"

if (-not (Test-Path -LiteralPath $ScriptDir)) {
    New-Item -ItemType Directory -Path $ScriptDir | Out-Null
}

$narration = @"
Namaste, and welcome to the MSG Ticketwave demo.

In this video, we will see the complete end to end flow of the project, from search to booking, payment, support, operations, and administration.

The application opens on the TicketWave operations console. On the left side, the presenter can select the demo actor, connect to the backend API, and use account functions like login, registration, password recovery, and profile management.

The guest journey starts with search and discovery. A guest can search flights, buses, trains, or events by type, location, date, price range, and seat class.

After search, the user reviews matching schedules, compares fare and availability, and loads the seat inventory.

The seat map shows real time availability, seat class, and display price. Available seats can be selected, while held, booked, or blocked seats are protected.

Next, the customer assigns passenger details to each selected seat. The demo supports both seeded passenger records and new passenger information.

When the customer holds the seats, the backend creates an initiated booking, generates a TicketWave P N R, creates booking items, and marks the seats as held.

The checkout screen summarizes passengers, seats, and total amount. The customer submits a demo payment using the exact booking total.

After payment, the booking is confirmed. The seats become booked, payment is recorded, and the system returns e-ticket details including P N R, route, passengers, seats, amount, and currency.

The manage booking screen supports post booking operations. Support or admin users can search by booking I D or P N R, and process cancellations and refunds.

Operators use the operator portal to create schedules, set base fares, generate seat inventory, and update seat status.

Admins use the admin panel to review user accounts and audit logs, giving stakeholders governance visibility.

To summarize, MSG Ticketwave demonstrates the core ticketing lifecycle: search, select, hold, pay, ticket, manage, operate, and audit.
"@

Add-Type -AssemblyName System.Speech
$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer
try {
    $synth.SelectVoiceByHints(
        [System.Speech.Synthesis.VoiceGender]::Female,
        [System.Speech.Synthesis.VoiceAge]::Adult,
        0,
        [System.Globalization.CultureInfo]::GetCultureInfo("en-IN")
    )
} catch {
    try {
        $synth.SelectVoiceByHints(
            [System.Speech.Synthesis.VoiceGender]::Female,
            [System.Speech.Synthesis.VoiceAge]::Adult,
            0,
            [System.Globalization.CultureInfo]::GetCultureInfo("en-US")
        )
    } catch {
        $synth.SelectVoiceByHints(
            [System.Speech.Synthesis.VoiceGender]::Male,
            [System.Speech.Synthesis.VoiceAge]::Adult,
            0,
            [System.Globalization.CultureInfo]::GetCultureInfo("en-US")
        )
    }
}
$synth.Rate = 3
$synth.Volume = 100
$synth.SetOutputToWaveFile($AudioOut)
$synth.Speak($narration)
$synth.SetOutputToNull()
$synth.Dispose()

$slides = @(
    @{ file = "01-account-login.png"; title = "Account and demo actor"; caption = "Configure backend, choose demo actor, and access account workflows." },
    @{ file = "02-search-discovery-results.png"; title = "Search and discovery"; caption = "Guests search routes and events by type, location, date, price, and seat class." },
    @{ file = "03-schedule-results-load-seats.png"; title = "Schedule results"; caption = "Review matching schedules, fares, availability, and load seat inventory." },
    @{ file = "04-seat-map-selection.png"; title = "Seat selection"; caption = "Select available seats and view class-based real time pricing." },
    @{ file = "05-passenger-details-before-hold.png"; title = "Passenger assignment"; caption = "Assign seeded or new passenger details to selected seats." },
    @{ file = "06-booking-hold-created.png"; title = "Booking hold"; caption = "Create an initiated booking, generate PNR, and hold selected seats." },
    @{ file = "07-checkout-before-payment.png"; title = "Checkout"; caption = "Review passengers, seats, fare, and payment reference before confirmation." },
    @{ file = "08-payment-eticket-confirmed.png"; title = "Payment and e-ticket"; caption = "Confirm demo payment and receive ticket evidence." },
    @{ file = "09-manage-booking.png"; title = "Manage booking"; caption = "Support/admin lookup by booking ID or PNR and refund entry point." },
    @{ file = "10-operator-portal.png"; title = "Operator portal"; caption = "Create schedules, manage fares, and update inventory status." },
    @{ file = "11-admin-panel-audit.png"; title = "Admin and audit"; caption = "Review users and audit logs for governance." }
)

$manifest = [ordered]@{
    title = "MSG Ticketwave End-to-End Demo"
    audio = "msg-ticketwave-demo-narration.wav"
    output = "MSG_Ticketwave_End_to_End_Demo_Video.webm"
    slides = $slides
}
$manifest | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $ManifestOut -Encoding UTF8

$html = @"
<!doctype html>
<html>
<head>
  <meta charset="utf-8" />
  <title>MSG Ticketwave Demo Renderer</title>
  <style>
    html, body {
      margin: 0;
      width: 100%;
      height: 100%;
      background: #0f243d;
      overflow: hidden;
    }
    canvas {
      width: 1280px;
      height: 720px;
      display: block;
    }
  </style>
</head>
<body>
<canvas id="stage" width="1280" height="720"></canvas>
<script>
const manifest = $($manifest | ConvertTo-Json -Depth 5);
const canvas = document.getElementById("stage");
const ctx = canvas.getContext("2d");
const W = canvas.width;
const H = canvas.height;

function loadImage(src) {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = reject;
    img.src = "../screenshots/end-to-end/" + src;
  });
}

async function loadAudioBuffer(audioContext, src) {
  const response = await fetch(src);
  const buffer = await response.arrayBuffer();
  return await audioContext.decodeAudioData(buffer);
}

function roundedRect(x, y, w, h, r) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r);
  ctx.arcTo(x, y, x + w, y, r);
  ctx.closePath();
}

function drawCover(progress) {
  const g = ctx.createLinearGradient(0, 0, W, H);
  g.addColorStop(0, "#0f243d");
  g.addColorStop(0.55, "#17365d");
  g.addColorStop(1, "#0f9f9a");
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, W, H);
  ctx.fillStyle = "rgba(255,255,255,0.08)";
  for (let i = 0; i < 8; i++) {
    ctx.beginPath();
    ctx.arc(1050 + i * 22, 105 + i * 13, 190 - i * 13, 0, Math.PI * 2);
    ctx.strokeStyle = "rgba(255,255,255,0.08)";
    ctx.lineWidth = 2;
    ctx.stroke();
  }
  ctx.fillStyle = "#ffffff";
  ctx.font = "900 68px Aptos Display, Segoe UI, Arial";
  ctx.fillText("MSG Ticketwave", 92, 236);
  ctx.font = "300 32px Aptos, Segoe UI, Arial";
  ctx.fillStyle = "#dcecff";
  ctx.fillText("End-to-end project flow demo", 96, 292);
  ctx.font = "600 24px Aptos, Segoe UI, Arial";
  ctx.fillStyle = "#ffffff";
  ctx.fillText("Search  •  Seats  •  Booking  •  Payment  •  Support  •  Admin", 96, 390);
}

function drawScene(slide, img, sceneProgress, index, total) {
  ctx.fillStyle = "#eef4fb";
  ctx.fillRect(0, 0, W, H);

  const topG = ctx.createLinearGradient(0, 0, W, 0);
  topG.addColorStop(0, "#0f243d");
  topG.addColorStop(0.6, "#17365d");
  topG.addColorStop(1, "#0f9f9a");
  ctx.fillStyle = topG;
  ctx.fillRect(0, 0, W, 86);

  ctx.fillStyle = "#ffffff";
  ctx.font = "800 30px Aptos Display, Segoe UI, Arial";
  ctx.fillText(slide.title, 38, 48);
  ctx.font = "400 17px Aptos, Segoe UI, Arial";
  ctx.fillStyle = "#d9f2f1";
  ctx.fillText("Step " + (index + 1) + " of " + total, 1100, 49);

  const imgBox = { x: 38, y: 116, w: 805, h: 566 };
  const scale = Math.max(imgBox.w / img.width, imgBox.h / img.height) * (1 + sceneProgress * 0.015);
  const iw = img.width * scale;
  const ih = img.height * scale;
  const ix = imgBox.x + (imgBox.w - iw) / 2;
  const iy = imgBox.y + (imgBox.h - ih) / 2;

  ctx.save();
  roundedRect(imgBox.x, imgBox.y, imgBox.w, imgBox.h, 18);
  ctx.clip();
  ctx.drawImage(img, ix, iy, iw, ih);
  ctx.restore();
  ctx.strokeStyle = "#c7d6e7";
  ctx.lineWidth = 2;
  roundedRect(imgBox.x, imgBox.y, imgBox.w, imgBox.h, 18);
  ctx.stroke();

  const panelX = 880;
  const panelY = 138;
  const panelW = 352;
  const panelH = 452;
  ctx.fillStyle = "#ffffff";
  roundedRect(panelX, panelY, panelW, panelH, 20);
  ctx.fill();
  ctx.strokeStyle = "#c7d6e7";
  ctx.stroke();

  ctx.fillStyle = "#1663d8";
  ctx.font = "900 34px Aptos Display, Segoe UI, Arial";
  ctx.fillText("Workflow focus", panelX + 28, panelY + 62);

  ctx.fillStyle = "#172033";
  ctx.font = "600 24px Aptos, Segoe UI, Arial";
  wrapText(slide.caption, panelX + 28, panelY + 120, panelW - 56, 34);

  ctx.fillStyle = "#617087";
  ctx.font = "400 20px Aptos, Segoe UI, Arial";
  wrapText("This screen is captured from the live app and demonstrates the business flow together with the backend API behavior.", panelX + 28, panelY + 252, panelW - 56, 30);

  const progressW = 300;
  ctx.fillStyle = "#dbe4ef";
  roundedRect(panelX + 28, panelY + panelH - 62, progressW, 10, 5);
  ctx.fill();
  ctx.fillStyle = "#0f9f9a";
  roundedRect(panelX + 28, panelY + panelH - 62, progressW * ((index + sceneProgress) / total), 10, 5);
  ctx.fill();
}

function wrapText(text, x, y, maxWidth, lineHeight) {
  const words = text.split(" ");
  let line = "";
  for (const word of words) {
    const test = line ? line + " " + word : word;
    if (ctx.measureText(test).width > maxWidth && line) {
      ctx.fillText(line, x, y);
      line = word;
      y += lineHeight;
    } else {
      line = test;
    }
  }
  if (line) ctx.fillText(line, x, y);
}

function drawOutro(progress) {
  ctx.fillStyle = "#0f243d";
  ctx.fillRect(0, 0, W, H);
  ctx.fillStyle = "#ffffff";
  ctx.font = "900 58px Aptos Display, Segoe UI, Arial";
  ctx.fillText("End-to-end flow complete", 90, 238);
  ctx.font = "400 28px Aptos, Segoe UI, Arial";
  ctx.fillStyle = "#dcecff";
  ctx.fillText("Search. Select. Hold. Pay. Ticket. Manage. Operate. Audit.", 94, 305);
  ctx.font = "600 24px Aptos, Segoe UI, Arial";
  ctx.fillStyle = "#8fe7e1";
  ctx.fillText("MSG Ticketwave capstone demo", 94, 392);
}

window.renderDemoVideo = async function() {
  const images = await Promise.all(manifest.slides.map(s => loadImage(s.file)));
  const audioContext = new AudioContext({ sampleRate: 48000 });
  const audioBuffer = await loadAudioBuffer(audioContext, manifest.audio);
  const destination = audioContext.createMediaStreamDestination();
  const source = audioContext.createBufferSource();
  source.buffer = audioBuffer;
  source.connect(destination);
  source.connect(audioContext.destination);

  const canvasStream = canvas.captureStream(20);
  const mixedStream = new MediaStream([
    ...canvasStream.getVideoTracks(),
    ...destination.stream.getAudioTracks()
  ]);
  const mimeType = MediaRecorder.isTypeSupported("video/webm;codecs=vp9,opus")
    ? "video/webm;codecs=vp9,opus"
    : "video/webm;codecs=vp8,opus";
  const recorder = new MediaRecorder(mixedStream, { mimeType, videoBitsPerSecond: 1100000, audioBitsPerSecond: 96000 });
  const chunks = [];
  recorder.ondataavailable = event => {
    if (event.data && event.data.size) chunks.push(event.data);
  };

  const duration = audioBuffer.duration;
  const coverDuration = Math.min(5, duration * 0.08);
  const outroDuration = Math.min(6, duration * 0.1);
  const slideDuration = (duration - coverDuration - outroDuration) / manifest.slides.length;
  const transition = 0.45;
  const startedAt = performance.now();

  function frame(now) {
    const t = (now - startedAt) / 1000;
    if (t < coverDuration) {
      drawCover(t / coverDuration);
    } else if (t < coverDuration + slideDuration * manifest.slides.length) {
      const local = t - coverDuration;
      const idx = Math.min(manifest.slides.length - 1, Math.floor(local / slideDuration));
      const inSlide = local - idx * slideDuration;
      drawScene(manifest.slides[idx], images[idx], Math.min(1, inSlide / slideDuration), idx, manifest.slides.length);
      if (inSlide < transition && idx > 0) {
        ctx.fillStyle = "rgba(238,244,251," + (1 - inSlide / transition) * 0.35 + ")";
        ctx.fillRect(0, 0, W, H);
      }
    } else {
      drawOutro((t - coverDuration - slideDuration * manifest.slides.length) / outroDuration);
    }
    if (t < duration + 0.3) requestAnimationFrame(frame);
  }

  recorder.start(1000);
  source.start();
  requestAnimationFrame(frame);
  await new Promise(resolve => {
    source.onended = () => setTimeout(resolve, 500);
  });
  recorder.stop();
  await new Promise(resolve => recorder.onstop = resolve);
  const blob = new Blob(chunks, { type: mimeType });
  const arrayBuffer = await blob.arrayBuffer();
  const bytes = Array.from(new Uint8Array(arrayBuffer));
  return { bytes, mimeType, duration, size: blob.size };
};
</script>
</body>
</html>
"@

Set-Content -LiteralPath $HtmlOut -Value $html -Encoding UTF8

Write-Output "Created $AudioOut"
Write-Output "Created $ManifestOut"
Write-Output "Created $HtmlOut"
