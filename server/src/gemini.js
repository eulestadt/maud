import { fetch } from "undici";

const MODEL = "gemini-3.1-flash-lite";
const ENDPOINT = `https://generativelanguage.googleapis.com/v1beta/models/${MODEL}:generateContent`;

export async function summarizeTranscript({ apiKey, transcript, titleHint }) {
  const prompt = `You summarize meeting / conversation transcripts for the maud voice recorder app.

Return ONLY valid JSON with this shape:
{
  "title": "short auto title",
  "gist": "1-2 sentence summary",
  "bullets": ["key point", "..."],
  "actionItems": [{"text": "action", "done": false}]
}

Rules:
- title: <= 8 words, concrete, no quotes
- gist: plain language
- bullets: 3-7 items
- actionItems: concrete next steps; empty array if none
- Prefer speaker-aware phrasing when speaker labels are present

Optional title hint: ${titleHint || "(none)"}

Transcript:
${transcript.slice(0, 120_000)}`;

  const res = await fetch(`${ENDPOINT}?key=${encodeURIComponent(apiKey)}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      contents: [{ role: "user", parts: [{ text: prompt }] }],
      generationConfig: {
        temperature: 0.3,
        responseMimeType: "application/json",
      },
    }),
  });

  if (!res.ok) {
    throw new Error(`Gemini failed: ${res.status} ${await res.text()}`);
  }

  const data = await res.json();
  const text =
    data?.candidates?.[0]?.content?.parts?.map((p) => p.text).join("") || "";
  const parsed = safeJson(text);

  return {
    title: String(parsed.title || "Untitled recording").slice(0, 120),
    gist: String(parsed.gist || "").slice(0, 1000),
    bullets: Array.isArray(parsed.bullets)
      ? parsed.bullets.map((b) => String(b)).slice(0, 12)
      : [],
    actionItems: Array.isArray(parsed.actionItems)
      ? parsed.actionItems
          .map((a) => ({
            text: String(a?.text || a || ""),
            done: Boolean(a?.done),
          }))
          .filter((a) => a.text)
          .slice(0, 20)
      : [],
    model: MODEL,
    generatedAt: new Date().toISOString(),
  };
}

function safeJson(text) {
  try {
    return JSON.parse(text);
  } catch {
    const match = text.match(/\{[\s\S]*\}/);
    if (match) {
      try {
        return JSON.parse(match[0]);
      } catch {
        /* fall through */
      }
    }
    return {
      title: "Untitled recording",
      gist: text.slice(0, 280),
      bullets: [],
      actionItems: [],
    };
  }
}
