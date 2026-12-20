import { useEffect, useRef, useState } from "react";

interface RecognitionResultEvent {
  results: ArrayLike<ArrayLike<{ transcript: string }>>;
}
interface Recognition {
  lang: string;
  interimResults: boolean;
  onresult: ((e: RecognitionResultEvent) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
}
type RecognitionCtor = new () => Recognition;

function ctor(): RecognitionCtor | null {
  const w = window as unknown as { SpeechRecognition?: RecognitionCtor; webkitSpeechRecognition?: RecognitionCtor };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

/** Dictation button; renders nothing when the browser has no SpeechRecognition. */
export function VoiceButton({ onText }: { onText: (t: string) => void }) {
  const [listening, setListening] = useState(false);
  const [msg, setMsg] = useState("");
  const rec = useRef<Recognition | null>(null);
  const Ctor = ctor();

  useEffect(() => () => rec.current?.stop(), []);
  if (Ctor === null) return null;

  const toggle = () => {
    if (listening) {
      rec.current?.stop();
      return;
    }
    try {
      const r = new Ctor();
      r.lang = "en-IN";
      r.interimResults = false;
      r.onresult = (e) => {
        const t = Array.from(e.results, (x) => x[0]?.transcript ?? "").join(" ").trim();
        if (t !== "") onText(t);
      };
      r.onerror = () => setMsg("Voice input is unavailable (offline or microphone blocked). Type the question instead.");
      r.onend = () => setListening(false);
      rec.current = r;
      setMsg("");
      r.start();
      setListening(true);
    } catch {
      setListening(false);
      setMsg("Voice input could not start. Type the question instead.");
    }
  };

  return (
    <>
      <button type="button" className="btn secondary" aria-pressed={listening} onClick={toggle}>
        {listening ? "Stop voice" : "Voice"}
      </button>
      {msg !== "" && <span className="hint small" role="status">{msg}</span>}
    </>
  );
}
