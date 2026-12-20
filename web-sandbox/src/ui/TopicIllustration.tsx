import type { ReactNode } from "react";
import type { NcertTopic } from "../ncert/types";

/**
 * Line-art figure per topic, same language as the Android TopicIllustration: 100 x 100 box, 3.2-unit round strokes,
 * hand-dashed trails, 55% ink for secondary lines, paper fill. Decorative, so hidden from assistive tech.
 */
const W = 3.2;
const INK = "var(--ink)";
const FILL = "var(--paper)";

type LineProps = { x1: number; y1: number; x2: number; y2: number; k?: number; a?: number };
const Ln = ({ x1, y1, x2, y2, k = 1, a = 1 }: LineProps) => (
  <line x1={x1} y1={y1} x2={x2} y2={y2} stroke={INK} strokeWidth={W * k} strokeOpacity={a} strokeLinecap="round" />
);

/** Dashed by hand: n short strokes along the segment. */
const Dash = ({ x1, y1, x2, y2, n = 4, k = 0.8, a = 1 }: LineProps & { n?: number }) => (
  <>
    {Array.from({ length: n }, (_, i) => {
      const t0 = i / n;
      const t1 = t0 + 0.55 / n;
      return <Ln key={i} x1={x1 + (x2 - x1) * t0} y1={y1 + (y2 - y1) * t0} x2={x1 + (x2 - x1) * t1} y2={y1 + (y2 - y1) * t1} k={k} a={a} />;
    })}
  </>
);

const Head = ({ x, y, from }: { x: number; y: number; from: [number, number] }) => {
  const ang = Math.atan2(y - from[1], x - from[0]);
  return (
    <>
      {[2.6, -2.6].map((d) => (
        <Ln key={d} x1={x} y1={y} x2={x + 8 * Math.cos(ang + d)} y2={y + 8 * Math.sin(ang + d)} />
      ))}
    </>
  );
};
const Arrow = (p: LineProps) => (
  <>
    <Ln {...p} />
    <Head x={p.x2} y={p.y2} from={[p.x1, p.y1]} />
  </>
);

const Ball = ({ cx, cy, r }: { cx: number; cy: number; r: number }) => (
  <circle cx={cx} cy={cy} r={r} fill={FILL} stroke={INK} strokeWidth={W} />
);
const Dot = ({ cx, cy, r }: { cx: number; cy: number; r: number }) => <circle cx={cx} cy={cy} r={r} fill={INK} />;
const Box = ({ x, y, w, h, solid = false }: { x: number; y: number; w: number; h: number; solid?: boolean }) => (
  <rect x={x} y={y} width={w} height={h} rx={3} fill={solid ? INK : FILL} fillOpacity={1} stroke={INK} strokeWidth={W} strokeLinejoin="round" />
);
const Curve = ({ d, k = 1, a = 1, fill = "none" }: { d: string; k?: number; a?: number; fill?: string }) => (
  <path d={d} fill={fill} stroke={INK} strokeWidth={W * k} strokeOpacity={a} strokeLinecap="round" strokeLinejoin="round" />
);
const Floor = ({ y }: { y: number }) => <Ln x1={8} y1={y} x2={92} y2={y} />;

const quad = (t: number, p0: number, p1: number, p2: number) => (1 - t) * (1 - t) * p0 + 2 * t * (1 - t) * p1 + t * t * p2;

function Projectile() {
  const px = (t: number) => quad(t, 14, 50, 88);
  const py = (t: number) => quad(t, 84, -8, 84);
  return (
    <>
      <Floor y={90} />
      {Array.from({ length: 9 }, (_, i) => (
        <Ln key={i} x1={px(i / 9)} y1={py(i / 9)} x2={px(i / 9 + 0.5 / 9)} y2={py(i / 9 + 0.5 / 9)} k={0.8} a={0.55} />
      ))}
      <Dot cx={14} cy={84} r={3.5} />
      <Arrow x1={14} y1={84} x2={36} y2={62} />
      <Ball cx={px(0.68)} cy={py(0.68)} r={7} />
    </>
  );
}

function Circular() {
  const cx = 50, cy = 52, r = 32, th = -0.7;
  const ux = Math.cos(th), uy = Math.sin(th);
  const bx = cx + r * ux, by = cy + r * uy;
  return (
    <>
      <circle cx={cx} cy={cy} r={r} fill="none" stroke={INK} strokeOpacity={0.55} strokeWidth={W * 0.8} />
      <Dot cx={cx} cy={cy} r={2.6} />
      <Dash x1={cx} y1={cy} x2={bx - 9 * ux} y2={by - 9 * uy} n={3} />
      <Arrow x1={bx - 8 * uy} y1={by + 8 * ux} x2={bx - 28 * uy} y2={by + 28 * ux} />
      <Arrow x1={bx - 9 * ux} y1={by - 9 * uy} x2={bx - 24 * ux} y2={by - 24 * uy} k={0.8} />
      <Ball cx={bx} cy={by} r={7} />
    </>
  );
}

const mirrorPt = (t: number): [number, number] => [quad(t, 74, 98, 74), quad(t, 16, 50, 84)];

function Mirror() {
  const fx = 58, fy = 50;
  return (
    <>
      <Ln x1={6} y1={50} x2={94} y2={50} k={0.7} a={0.55} />
      {[1, 2, 3, 4, 5, 6].map((i) => {
        const [x, y] = mirrorPt(i / 7);
        return <Ln key={i} x1={x} y1={y} x2={x + 5} y2={y + 4} k={0.7} />;
      })}
      <Curve d="M74 16 Q98 50 74 84" />
      {[0.265, 0.735].map((t) => {
        const [hx, hy] = mirrorPt(t);
        return (
          <g key={t}>
            <Ln x1={8} y1={hy} x2={hx} y2={hy} k={0.8} />
            <Ln x1={hx} y1={hy} x2={hx + 1.4 * (fx - hx)} y2={hy + 1.4 * (fy - hy)} k={0.8} />
          </g>
        );
      })}
      <Dot cx={fx} cy={fy} r={2.6} />
    </>
  );
}

function Lens() {
  const fx = 86;
  return (
    <>
      <Ln x1={6} y1={50} x2={94} y2={50} k={0.7} a={0.55} />
      {[32, 68].map((ry) => (
        <g key={ry}>
          <Ln x1={6} y1={ry} x2={50} y2={ry} k={0.8} />
          <Ln x1={50} y1={ry} x2={fx} y2={50} k={0.8} />
          <Ln x1={fx} y1={50} x2={fx + 6} y2={50 + (50 - ry) * 0.17} k={0.8} />
        </g>
      ))}
      <Curve d="M50 14 Q68 50 50 86 Q32 50 50 14 Z" fill={FILL} />
      <Dot cx={fx} cy={50} r={2.6} />
    </>
  );
}

function Vectors() {
  const ox = 20, oy = 78, ax = 64, ay = 72, bx = 38, by = 28;
  const rx = ax + bx - ox, ry = ay + by - oy;
  const len = Math.hypot(rx - ox, ry - oy);
  const ex = ox + ((rx - ox) * (len - 8)) / len, ey = oy + ((ry - oy) * (len - 8)) / len;
  return (
    <>
      <Dash x1={ax} y1={ay} x2={rx} y2={ry} k={0.7} a={0.55} />
      <Dash x1={bx} y1={by} x2={rx} y2={ry} k={0.7} a={0.55} />
      <Arrow x1={ox} y1={oy} x2={ax} y2={ay} />
      <Arrow x1={ox} y1={oy} x2={bx} y2={by} />
      <Dash x1={ox} y1={oy} x2={ex} y2={ey} n={6} />
      <Head x={rx} y={ry} from={[ox, oy]} />
      <Dot cx={ox} cy={oy} r={3.2} />
    </>
  );
}

const FIGURES: Record<NcertTopic, () => ReactNode> = {
  KINEMATICS_1D: () => (
    <>
      <Floor y={84} />
      <Dash x1={8} y1={66} x2={36} y2={66} a={0.55} />
      <Box x={40} y={52} w={34} h={20} />
      <Ball cx={48} cy={76} r={5} />
      <Ball cx={66} cy={76} r={5} />
      <Arrow x1={44} y1={34} x2={84} y2={34} />
    </>
  ),
  FREE_FALL: () => (
    <>
      <Floor y={92} />
      <Ln x1={36} y1={86} x2={30} y2={80} k={0.8} />
      <Ln x1={64} y1={86} x2={70} y2={80} k={0.8} />
      <Dash x1={50} y1={8} x2={50} y2={40} a={0.55} />
      <Ball cx={50} cy={62} r={15} />
      <Arrow x1={82} y1={22} x2={82} y2={70} />
    </>
  ),
  PROJECTILE: Projectile,
  SHM_PENDULUM: () => (
    <>
      <Ln x1={30} y1={8} x2={70} y2={8} />
      <Curve d="M25 65 Q50 75 75 65" k={0.7} a={0.55} />
      <circle cx={75} cy={64.6} r={8} fill="none" stroke={INK} strokeOpacity={0.35} strokeWidth={W * 0.7} />
      <Ln x1={50} y1={8} x2={28.6} y2={56.6} />
      <Ball cx={25} cy={64.6} r={8.5} />
      <Ln x1={12} y1={52} x2={20} y2={55} k={0.8} />
      <Ln x1={10} y1={62} x2={18} y2={62} k={0.8} />
    </>
  ),
  WORK_ENERGY: () => (
    <>
      <Floor y={82} />
      <Arrow x1={6} y1={67} x2={24} y2={67} />
      <Box x={26} y={54} w={28} h={26} />
      <rect x={66} y={62} width={10} height={18} fill={INK} fillOpacity={0.55} />
      <Box x={66} y={62} w={10} h={18} />
      <rect x={82} y={46} width={10} height={34} fill={INK} />
      <Box x={82} y={46} w={10} h={34} />
    </>
  ),
  CIRCULAR_MOTION: Circular,
  OPTICS_MIRROR: Mirror,
  OPTICS_LENS: Lens,
  VECTORS: Vectors,
};

export function TopicIllustration({ topic, size = 88 }: { topic: NcertTopic; size?: number }) {
  const Figure = FIGURES[topic];
  return (
    <svg className="topic-fig" viewBox="0 0 100 100" width={size} height={size} aria-hidden="true" focusable="false">
      <Figure />
    </svg>
  );
}
