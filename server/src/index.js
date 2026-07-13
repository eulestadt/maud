import cors from "cors";
import express from "express";
import multer from "multer";
import { AssemblyAI } from "./assemblyai.js";
import { summarizeTranscript } from "./gemini.js";

const app = express();
const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: 25 * 1024 * 1024 },
});

const PORT = Number(process.env.PORT || 3000);
const ASSEMBLYAI_API_KEY = process.env.ASSEMBLYAI_API_KEY;
const GEMINI_API_KEY = process.env.GEMINI_API_KEY;

app.use(cors());
app.use(express.json({ limit: "2mb" }));

app.get("/health", (_req, res) => {
  res.json({
    ok: true,
    service: "maud-api",
    assemblyai: Boolean(ASSEMBLYAI_API_KEY),
    gemini: Boolean(GEMINI_API_KEY),
  });
});

app.post("/v1/transcribe", upload.single("audio"), async (req, res) => {
  try {
    if (!ASSEMBLYAI_API_KEY) {
      return res.status(500).json({ error: "ASSEMBLYAI_API_KEY not configured" });
    }
    if (!req.file) {
      return res.status(400).json({ error: "Missing audio file field 'audio'" });
    }

    const client = new AssemblyAI(ASSEMBLYAI_API_KEY);
    const result = await client.transcribeWithDiarization(
      req.file.buffer,
      req.file.mimetype || "audio/mp4"
    );

    res.json(result);
  } catch (err) {
    console.error("transcribe failed", err);
    res.status(502).json({
      error: "Transcription failed",
      detail: String(err?.message || err),
    });
  }
});

app.post("/v1/summarize", async (req, res) => {
  try {
    if (!GEMINI_API_KEY) {
      return res.status(500).json({ error: "GEMINI_API_KEY not configured" });
    }

    const { transcript, titleHint } = req.body || {};
    if (!transcript || typeof transcript !== "string") {
      return res.status(400).json({ error: "Missing transcript string" });
    }

    const summary = await summarizeTranscript({
      apiKey: GEMINI_API_KEY,
      transcript,
      titleHint,
    });

    res.json(summary);
  } catch (err) {
    console.error("summarize failed", err);
    res.status(502).json({
      error: "Summarization failed",
      detail: String(err?.message || err),
    });
  }
});

app.listen(PORT, () => {
  console.log(`maud-api listening on :${PORT}`);
});
