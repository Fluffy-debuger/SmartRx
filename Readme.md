# SmartRx

SmartRx is a small Android project that helps users read and manage doctor prescriptions more easily.

The app allows users to upload a prescription image, extracts useful information using AI, stores records, and creates medicine reminders.

---

## Features

* Upload prescription images
* Extract structured information from prescriptions using AI
* Display:

  * Diagnosis
  * Prescribed medicines
  * Dosage
  * Duration
  * Doctor advice
  * Follow-up date
* Generate medicine reminder schedules
* View prescription history
* Translate medical text into simpler language

---
## Project Architecture
![](samples/arch_workflow.jpg)
---

## Screenshots

### Login

![Login Screen](samples/Screenshot_20260403-173601.AIHealthCareAssistant.png)

---

### Home – Upload Prescription

![Home Screen](samples/Screenshot_20260403-173554.AIHealthCareAssistant.png)

![Home Screen](samples/Screenshot_20260403-173622.AIHealthCareAssistant.png)

---
### Active Alarms

![Alarm Screen](samples/Screenshot_20260403-173637.AIHealthCareAssistant.png)

---

### Medical Details

![Medical Details](samples/Screenshot_20260403-173642.AIHealthCareAssistant.png)

---

### Prescription History

![History Screen](samples/Screenshot_20260403-173658.AIHealthCareAssistant.png)



---

## Tech Stack

### Android (Frontend)

* Kotlin
* Jetpack Compose
* Retrofit
* Material Design

### Backend

* FastAPI
* Gemini API
* MongoDB
* Motor

---

## API Endpoints

### Upload Prescription

```http
POST /api/upload
```

Form Data:

```text
file
user_id
```

Example Response:

```json
{
  "status": "success",
  "data": {
    "diagnosis": "Fever",
    "medicines": [],
    "advice": [],
    "follow_up_date": "2026-04-10"
  }
}
```

---

### Get History

```http
GET /api/history/{user_id}
```

Returns previously uploaded prescriptions.

---

### Translate Medical Text

```http
POST /api/translate
```

Request:

```json
{
  "prescription_text": "...",
  "target_language": "English"
}
```

---

### Generate Medicine Schedule

```http
POST /api/schedule
```

Request:

```json
{
  "dosage_string": "1 Morning, 1 Night",
  "duration_days": 8
}
```

---

## Local Setup

### Backend

Install dependencies:

```bash
pip install fastapi uvicorn motor pillow google-generativeai python-multipart
```

Start server:

```bash
uvicorn main:app --reload
```

Server:

```text
http://127.0.0.1:8000
```

---

### Android

Open the project in Android Studio.

Update base URL:

```kotlin
private const val BASE_URL = "http://10.0.2.2:8000"
```

Run the app.

---

## Current Limitations

* Prescription extraction depends on image quality
* Alarm timing uses simple fixed schedules
* Medical interpretation is not medical advice

---

## Future Improvements

* Multiple language support
* Medicine interaction warnings
* Smarter reminder schedules

---
## Note
This project does not replace professional medical advice.

