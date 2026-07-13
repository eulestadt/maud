import { fetch } from "undici";

const BASE = "https://api.assemblyai.com/v2";

export class AssemblyAI {
  constructor(apiKey) {
    this.apiKey = apiKey;
  }

  async transcribeWithDiarization(buffer, contentType) {
    const uploadUrl = await this.#upload(buffer, contentType);
    const transcriptId = await this.#createTranscript(uploadUrl);
    const transcript = await this.#poll(transcriptId);

    if (transcript.status === "error") {
      throw new Error(transcript.error || "AssemblyAI transcription error");
    }

    const utterances = (transcript.utterances || []).map((u, index) => ({
      id: `${transcriptId}-${index}`,
      speaker: mapSpeaker(u.speaker),
      text: u.text || "",
      startMs: Math.round((u.start || 0)),
      endMs: Math.round((u.end || 0)),
    }));

    return {
      id: transcriptId,
      text: transcript.text || "",
      utterances,
      speakerCount: new Set(utterances.map((u) => u.speaker)).size,
      audioDurationMs: Math.round((transcript.audio_duration || 0) * 1000),
    };
  }

  async #upload(buffer, contentType) {
    const res = await fetch(`${BASE}/upload`, {
      method: "POST",
      headers: {
        authorization: this.apiKey,
        "content-type": contentType || "application/octet-stream",
      },
      body: buffer,
    });
    if (!res.ok) {
      throw new Error(`Upload failed: ${res.status} ${await res.text()}`);
    }
    const data = await res.json();
    if (!data.upload_url) throw new Error("Missing upload_url");
    return data.upload_url;
  }

  async #createTranscript(audioUrl) {
    const res = await fetch(`${BASE}/transcript`, {
      method: "POST",
      headers: {
        authorization: this.apiKey,
        "content-type": "application/json",
      },
      body: JSON.stringify({
        audio_url: audioUrl,
        speaker_labels: true,
        speech_model: "universal",
      }),
    });
    if (!res.ok) {
      throw new Error(`Create transcript failed: ${res.status} ${await res.text()}`);
    }
    const data = await res.json();
    if (!data.id) throw new Error("Missing transcript id");
    return data.id;
  }

  async #poll(id) {
    const started = Date.now();
    while (Date.now() - started < 180_000) {
      const res = await fetch(`${BASE}/transcript/${id}`, {
        headers: { authorization: this.apiKey },
      });
      if (!res.ok) {
        throw new Error(`Poll failed: ${res.status} ${await res.text()}`);
      }
      const data = await res.json();
      if (data.status === "completed" || data.status === "error") {
        return data;
      }
      await sleep(1500);
    }
    throw new Error("Transcription timed out");
  }
}

function mapSpeaker(label) {
  if (!label) return "Speaker 1";
  const letter = String(label).trim().toUpperCase();
  if (/^[A-Z]$/.test(letter)) {
    return `Speaker ${letter.charCodeAt(0) - 64}`;
  }
  if (/^\d+$/.test(letter)) return `Speaker ${letter}`;
  return `Speaker ${letter}`;
}

function sleep(ms) {
  return new Promise((r) => setTimeout(r, ms));
}
