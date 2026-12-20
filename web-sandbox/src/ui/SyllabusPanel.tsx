import { useEffect, useState } from "react";
import { LEVEL_LABEL, SYLLABUS, SYLLABUS_ORDER, type Lesson, type SyllabusLevel } from "../ncert/syllabus";
import type { NcertTopic } from "../ncert/types";
import { PhysicsScenePlayer } from "./PhysicsScenePlayer";
import { TopicIllustration } from "./TopicIllustration";

type Filter = "ALL" | SyllabusLevel;
const FILTERS: { id: Filter; label: string }[] = [
  { id: "ALL", label: "All" },
  { id: "SCHOOL", label: "School" },
  { id: "JEE_NEET", label: "JEE / NEET" },
  { id: "ENGINEERING", label: "Engineering" },
];

const topicFromHash = (): NcertTopic | null => {
  const q = window.location.hash.split("?")[1] ?? "";
  const t = new URLSearchParams(q).get("topic");
  return t !== null && t in SYLLABUS ? (t as NcertTopic) : null;
};

/** Link target that opens the solver with a question already read. */
export const questionHref = (text: string): string => `#/question?q=${encodeURIComponent(text)}`;
export const lessonHref = (topic: NcertTopic): string => `#/syllabus?topic=${topic}`;

function LessonView({ lesson }: { lesson: Lesson }) {
  return (
    <article className="syl-detail" aria-labelledby="lesson-title">
      <p>
        <a className="btn secondary" href="#/syllabus">← All topics</a>
      </p>
      <PhysicsScenePlayer topic={lesson.id} />
      <h2 id="lesson-title">{lesson.title}</h2>
      <p className="hint">
        {lesson.chapter} · <strong>{LEVEL_LABEL[lesson.level]}</strong> · {lesson.examNote}
      </p>
      <h3>Formulas</h3>
      <ul className="syl-formulas">
        {lesson.formulas.map((f) => (
          <li key={f}><code>{f}</code></li>
        ))}
      </ul>
      <h3>What is happening</h3>
      <p>{lesson.intuition}</p>
      <p className="syl-mistake" role="note"><strong>Common mistake:</strong> {lesson.commonMistake}</p>
      <div className="row">
        <a className="btn primary" href={questionHref(lesson.sampleQuestion)}>Try sample question →</a>
        {lesson.linkedLab !== null && (
          <a className="btn secondary" href="#/">Open live lab</a>
        )}
      </div>
    </article>
  );
}

export function SyllabusPanel() {
  const [filter, setFilter] = useState<Filter>("ALL");
  const [topic, setTopic] = useState<NcertTopic | null>(topicFromHash);
  useEffect(() => {
    const on = () => setTopic(topicFromHash());
    window.addEventListener("hashchange", on);
    return () => window.removeEventListener("hashchange", on);
  }, []);

  if (topic !== null) return <section className="card"><LessonView lesson={SYLLABUS[topic]} /></section>;

  const shown = SYLLABUS_ORDER.map((id) => SYLLABUS[id]).filter((l) => filter === "ALL" || l.level === filter);
  return (
    <section className="card" aria-labelledby="syllabus-title">
      <h2 id="syllabus-title">Syllabus</h2>
      <p className="hint">Nine topics the offline engine can solve. Open one for the formulas, the intuition and a sample question.</p>
      <div className="experiments" role="group" aria-label="Level">
        {FILTERS.map((f) => (
          <button key={f.id} type="button" className="seg" aria-pressed={filter === f.id} onClick={() => setFilter(f.id)}>
            {f.label}
          </button>
        ))}
      </div>
      <ul className="syl-list">
        {shown.map((l) => (
          <li key={l.id} className="syl-item">
            <a href={lessonHref(l.id)}>
              <TopicIllustration topic={l.id} />
              <strong>{l.title}</strong>
              <span className="syl-pill">LESSON</span>
              <span className="hint">{l.chapter} · {LEVEL_LABEL[l.level]}</span>
              <code>{l.formulas[0]}</code>
            </a>
          </li>
        ))}
      </ul>
      <p className="hint">More chapters (Class 5–8 &amp; B.Tech) are on the roadmap — same offline engine.</p>
    </section>
  );
}
