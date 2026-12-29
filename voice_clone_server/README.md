# NewsReel Studio — Self-Hosted AI Voice Cloning Server

Connect true zero-shot voice cloning (**IndicF5** for Tamil/Tanglish/Indian languages or **Coqui XTTS-v2** for multilingual English) to the Android app with zero paid per-character API fees.

## Quick Run (GPU recommended)
```bash
cd voice_clone_server
pip install -r requirements.txt
export VOICE_CLONE_TOKEN="choose-a-strong-secret-token"
export CLONE_ENGINE="xtts_v2"   # or "indicf5" after installing ai4bharat/IndicF5
uvicorn app:app --host 0.0.0.0 --port 8000
```

Expose port `8000` over **HTTPS** (Hugging Face Spaces, Modal, RunPod Proxy, or Cloudflare Tunnel), then open **NewsReel Studio → Voice Studio → My Voice Sample Matcher → Custom AI Voice Clone Server**:
1. Record/upload a clean **10–20s sample of your own voice** (confirm consent).
2. Paste your `https://...` server URL and optional bearer token.
3. Tap **Test Connection** and enable **Use My Cloned Voice Server**.
4. Render any News Short, Newsline, or Funny Skit — your cloned voice will automatically feed the stitcher, SRT/JSON word-level captions, auto-ducking BGM, synced SFX, and `-14 LUFS` broadcast mastering.
