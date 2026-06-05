from fastapi import FastAPI, UploadFile, File, Form, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from motor.motor_asyncio import AsyncIOMotorClient
import google.generativeai as genai
import os
import json
from io import BytesIO
from PIL import Image
from datetime import datetime, timedelta
from typing import List, Optional

app = FastAPI(title="AI Health Assistant API")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

GEMINI_API_KEY = os.getenv("GEMINI_API_KEY")
genai.configure(api_key=GEMINI_API_KEY)
vision_model = genai.GenerativeModel('gemini-2.5-flash')
text_model = genai.GenerativeModel('gemini-2.5-flash')

MONGO_DETAILS = "mongodb://localhost:27017"
client = AsyncIOMotorClient(MONGO_DETAILS)
db = client.health_assistant
prescriptions_collection = db.get_collection("prescriptions")

class TranslationRequest(BaseModel):
    prescription_text: str
    target_language: str

class ScheduleRequest(BaseModel):
    dosage_string: str 
    duration_days: int
    start_date: Optional[str] = None 


VISION_PROMPT = """
You are an expert pharmacist AI. Analyze the prescription image.
Return STRICTLY a JSON object matching this exact schema:
{
  "diagnosis": "string (or null)",
  "medicines": [
    {
      "name": "string", 
      "dosage": "string (e.g., 1 Morning, 1 Night)", 
      "duration_days": integer (or null), 
      "instructions": "string (e.g., After Food)"
    }
  ],
  "advice": ["string"],
  "follow_up_date": "YYYY-MM-DD (or null)"
}
Do not use markdown blocks. Return only raw JSON.
"""

@app.post("/api/upload")
async def analyze_and_save(
    file: UploadFile = File(...), 
    user_id: str = Form(...)
):
    """Parses the prescription image and saves the structured data."""
    try:
        contents = await file.read()
        image = Image.open(BytesIO(contents))

        response = vision_model.generate_content([VISION_PROMPT, image])
        raw_text = response.text.strip().removeprefix("```json").removesuffix("```").strip()
        parsed_data = json.loads(raw_text)

        document = {
            "user_id": user_id,
            "timestamp": datetime.utcnow().isoformat(),
            "prescription_data": parsed_data
        }
        await prescriptions_collection.insert_one(document)

        return {"status": "success", "data": parsed_data}

    except json.JSONDecodeError:
        raise HTTPException(status_code=500, detail="Gemini failed to return valid JSON.")
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))


@app.get("/api/history/{user_id}")
async def get_history(user_id: str):
    """Retrieves all past prescriptions for a specific user."""
    cursor = prescriptions_collection.find({"user_id": user_id}).sort("timestamp", -1)
    history = await cursor.to_list(length=50)
    
    for doc in history:
        doc["_id"] = str(doc["_id"])
        
    return {"status": "success", "data": history}


@app.post("/api/translate")
async def translate_prescription(request: TranslationRequest):
    """Translates medical jargon into simple, patient-friendly language."""
    try:
        prompt = f"""
        Act as a friendly, empathetic doctor. Translate the following medical diagnosis 
        and medication list into simple, highly readable {request.target_language}.
        Avoid complex medical jargon. Ensure the tone is reassuring.
        
        Medical Data:
        {request.prescription_text}
        """
        response = text_model.generate_content(prompt)
        return {"status": "success", "translation": response.text}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))


@app.post("/api/schedule")
async def calculate_alarm_schedule(request: ScheduleRequest):
    """
    Calculates exact ISO timestamps for Android AlarmManager based on string dosages.
    MVP Logic: Morning = 08:00, Afternoon = 13:00, Night = 20:00.
    """
    try:
        dosage_lower = request.dosage_string.lower()
        days = request.duration_days if request.duration_days and request.duration_days > 0 else 1
        
        start_time = datetime.fromisoformat(request.start_date) if request.start_date else datetime.now()
        start_time = start_time.replace(minute=0, second=0, microsecond=0)

        schedule_times = []
        
        for day_offset in range(days):
            current_day = start_time + timedelta(days=day_offset)
            
            if "morning" in dosage_lower or "am" in dosage_lower:
                schedule_times.append(current_day.replace(hour=8).isoformat())
            if "afternoon" in dosage_lower or "noon" in dosage_lower:
                schedule_times.append(current_day.replace(hour=13).isoformat())
            if "night" in dosage_lower or "pm" in dosage_lower:
                schedule_times.append(current_day.replace(hour=20).isoformat())
                
        if not schedule_times:
            schedule_times.append(current_day.replace(hour=9).isoformat())

        return {
            "status": "success", 
            "total_alarms": len(schedule_times),
            "timestamps": schedule_times
        }
    except Exception as e:
         raise HTTPException(status_code=500, detail=str(e))