"""
NewsReel Studio — Free Open-Source Zero-Shot Voice Cloning Server (Starter)
Supports:
  - Coqui XTTS-v2 (multilingual English + 16 languages)
  - Drop-in hook for AI4Bharat IndicF5 (Tamil / Tanglish / Indian languages)

Deploy on a GPU host (Hugging Face Spaces, RunPod, Modal, or Google Colab + Cloudflare HTTPS tunnel)
and paste the HTTPS URL into Voice Studio -> My Voice Sample Matcher -> Custom Clone Server.
"""

import io
import os
import tempfile
from typing import Optional

from fastapi import FastAPI, File, Form, Header, HTTPException, UploadFile
from fastapi.responses import Response

app = FastAPI(title="NewsReel Voice Clone Server")

API_TOKEN = os.getenv("VOICE_CLONE_TOKEN", "").strip()
ENGINE_MODE = os.getenv("CLONE_ENGINE", "xtts_v2").strip().lower()

_tts_model = None


def _check_auth(authorization: Optional[str]):
    if not API_TOKEN:
        return
    if not authorization or authorization.strip() != f"Bearer {API_TOKEN}":
        raise HTTPException(status_code=401, detail="Invalid bearer token")


def _load_xtts():
    global _tts_model
    if _tts_model is None:
        import torch
        from TTS.api import TTS

        device = "cuda" if torch.cuda.is_available() else "cpu"
        _tts_model = TTS("tts_models/multilingual/multi-dataset/xtts_v2").to(device)
    return _tts_model


@app.get("/health")
def health(authorization: Optional[str] = Header(default=None)):
    _check_auth(authorization)
    return {"status": "ok", "engine": ENGINE_MODE}


@app.post("/clone-tts")
async def clone_tts(
    reference_audio: UploadFile = File(...),
    text: str = Form(...),
    language: str = Form("en"),
    speed: float = Form(1.0),
    authorization: Optional[str] = Header(default=None),
):
    _check_auth(authorization)
    cleaned_text = text.strip()
    if not cleaned_text:
        raise HTTPException(status_code=400, detail="text is required")

    suffix = os.path.splitext(reference_audio.filename or "ref.wav")[1] or ".wav"
    with tempfile.NamedTemporaryFile(delete=False, suffix=suffix) as ref_tmp:
        ref_path = ref_tmp.name
        ref_tmp.write(await reference_audio.read())

    out_path = ref_path + ".out.wav"
    try:
        if ENGINE_MODE == "indicf5":
            # AI4Bharat IndicF5 hook for high-realism Tamil & Indian-language zero-shot cloning:
            # pip install git+https://github.com/ai4bharat/IndicF5.git
            from transformers import AutoModel
            import soundfile as sf

            model = AutoModel.from_pretrained("ai4bharat/IndicF5", trust_remote_code=True)
            audio = model(
                cleaned_text,
                ref_audio_path=ref_path,
                ref_text="",
            )
            sf.write(out_path, audio, 24000, subtype="PCM_16")
        else:
            tts = _load_xtts()
            lang = "en" if language.lower().startswith("en") else language.lower()[:2]
            tts.tts_to_file(
                text=cleaned_text,
                speaker_wav=ref_path,
                language=lang,
                file_path=out_path,
                speed=max(0.8, min(1.3, float(speed))),
            )

        with open(out_path, "rb") as f:
            wav_bytes = f.read()
        return Response(content=wav_bytes, media_type="audio/wav")
    except Exception as exc:
        raise HTTPException(status_code=500, detail=f"Synthesis failed: {exc}")
    finally:
        for p in (ref_path, out_path):
            if os.path.exists(p):
                os.remove(p)
