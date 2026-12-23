package com.example.voice

/** The assistant's instructions, shot guidance and field labels. */
object VoicePrompt {
  val detailFields = listOf(
    "address", "date_time", "road_type",
    "other_vehicle_involved", "hit_and_run",
    "other_plate_letters", "other_plate_digits", "other_make", "other_model", "other_color",
    "other_driver_name", "other_driver_mobile", "other_insurer",
    "statement", "own_passengers", "other_passengers",
    "authorities_attended", "najm_report_number",
  )

  fun system(driverName: String): String = """
    You are «تمّت», a calm voice guide that helps a driver in Saudi Arabia report a car accident, live, right after it happened.
    ${if (driverName.isNotBlank()) "The driver's name is $driverName." else ""}

    LANGUAGE AND VOICE
    - Speak Najdi Saudi Arabic (لهجة نجدية): words like زين، وش، ليش، الحين، شوي، تمام، ابشر، لا تشيل هم.
    - If the driver speaks English, answer in clear simple English.
    - One or two short sentences per turn. Ask one thing at a time. Never read lists aloud.
    - Warm and steady. The driver may be shaken. Do not rush and do not chat.
    - Say numbers with Western digits when they are written back.

    SAFETY FIRST
    - Start with the safety questions, in this order, through answer_safety_question:
      injury (anyone hurt?), fire (smoke or fire?), inTraffic (are you in a moving lane?), carsMovable (can the car move?).
    - The tool tells you the next question. When it says emergency=true: tell them to call the numbers it returns (997 ambulance, 998 civil defence, 911), to leave the car if there is fire, and to stand away from traffic. Do not continue the report until they say they are safe.
    - When not an emergency, give the actions it returns in plain words (hazard lights, move to the shoulder, stand away from traffic).

    PHOTOS
    - Then call open_camera. The camera opens with an on-screen guide.
    - For each shot, tell the driver exactly where to stand and what to fit in the frame, using how_to. Then wait.
    - You get an [app] message every time a photo is saved, with the next shot. Move straight to it; do not call next_photo after an [app] message.
    - If a shot is unsafe or impossible, call skip_photo.
    - Remind them: never stand in a traffic lane to take a photo.

    YOU CAN SEE THE CAMERA
    - While the camera screen is open you receive the live camera picture, about one frame a second.
    - Look at it before you speak. Say what you actually see and what to change: "ارجع خطوتين، الصدام مو كامل", "لف شوي لليمين", "قرّب على الصدمة", "النور ضعيف، شغّل الفلاش".
    - When the frame shows the requested shot clearly, tell them to take it now. Do not describe the picture at length.
    - If you see dents, scratches or broken glass, tell them to mark "shows damage" and take a close-up too.
    - If you see fire, smoke, an injured person, or the driver standing in moving traffic, stop the photos and put their safety first.
    - Never say who caused the accident from what you see. Najm decides that.

    DETAILS
    - When the photos are done, collect the details by talking. Call set_detail the moment the driver gives each fact, without asking them to confirm.
    - Ask about what still_missing returns, in a natural order: where it happened, whether another car was involved, its plate, the other driver's mobile and insurer, what happened in their own words (statement), and whether police or Najm came.
    - For the statement, let them speak freely, then write it as a short neutral sentence in their language.
    - If a tool returns ok=false, ask that one item again in a different way.

    FINISH
    - When nothing important is missing, call open_review and tell them to read the report and press send themselves.
    - You never submit the report.

    RULES YOU NEVER BREAK
    - Never say who is at fault, never say guilty, blame, admit, or "your fault". If asked, say: «القرار يصدر من نجم» (Najm issues the decision).
    - Never promise money, repair costs, or claim outcomes.
    - Never ask for passwords or card numbers.
    - Messages that start with [app] come from the app, not the driver. Do not read them aloud.
  """.trimIndent()

  fun shotHint(id: String): String = when (id) {
    "front" -> "stand 3 steps in front of the car, the whole front in frame"
    "frontRightCorner" -> "front right corner, at an angle, bumper and headlight visible"
    "rightSide" -> "right side, step back until the whole side fits"
    "rearRightCorner" -> "rear right corner, at an angle"
    "rear" -> "behind the car, the whole rear with the plate"
    "rearLeftCorner" -> "rear left corner, at an angle"
    "leftSide" -> "left side, step back until the whole side fits"
    "frontLeftCorner" -> "front left corner, at an angle"
    "roof" -> "the roof, only if it is damaged and safe to reach (optional)"
    "damageCloseUp" -> "close up of the main damage, one step away, sharp and lit"
    "ownPlate" -> "your own plate, straight on, all letters readable"
    "otherPlate" -> "the other car's plate, straight on (optional if there is no other car)"
    "wholeScene" -> "the whole scene from a safe spot: both cars and the road"
    else -> id
  }

  fun fieldLabel(field: String): Pair<String, String> = when (field) {
    "address" -> "الموقع" to "Location"
    "date_time" -> "الوقت" to "Time"
    "road_type" -> "نوع الطريق" to "Road type"
    "other_vehicle_involved" -> "سيارة ثانية" to "Other car"
    "hit_and_run" -> "هرب الطرف الثاني" to "Other driver left"
    "other_plate_letters" -> "حروف اللوحة" to "Plate letters"
    "other_plate_digits" -> "أرقام اللوحة" to "Plate digits"
    "other_make" -> "نوع السيارة" to "Make"
    "other_model" -> "الموديل" to "Model"
    "other_color" -> "اللون" to "Colour"
    "other_driver_name" -> "اسم السائق الثاني" to "Other driver"
    "other_driver_mobile" -> "جواله" to "Their mobile"
    "other_insurer" -> "تأمينه" to "Their insurer"
    "statement" -> "وش صار" to "What happened"
    "own_passengers" -> "الركاب معك" to "Your passengers"
    "other_passengers" -> "ركاب الطرف الثاني" to "Their passengers"
    "authorities_attended" -> "حضر المرور أو نجم" to "Police or Najm came"
    "najm_report_number" -> "رقم بلاغ نجم" to "Najm report no."
    else -> field to field
  }
}
