import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import type { NcertTopic, VerifiedSolution } from "../ncert/types";
import { NCERT_TOPICS } from "../ncert/types";

/**
 * Animated 2D physics scene for all 9 NCERT topics, mirroring android/.../ui/PhysicsScenePlayer.kt.
 * 600 x 300 SVG, ~4 s playthrough, play/pause, replay and a scrubber. Values come from the solver's givens + answers
 * (same keys); with no solution the labels fall back to symbols. Physics rule: a flying ball only has mg acting.
 */
const CF = "#c62839"; // force
const CV = "#1f5fd6"; // velocity
const CA = "#e07b00"; // acceleration
const CD = "#1b5e63"; // dimensions and rays
const INK = "var(--ink)";
const PAPER = "var(--paper)";
const YELLOW = "#ffd60a";
const TEAL = "#2ec4b6";
const VW = 600;
const VH = 300;
const DURATION_MS = 4000;

type Vals = Record<string, number>;

export function sceneValues(s: VerifiedSolution | null | undefined): Vals {
  const m: Vals = {};
  s?.givens.forEach((g) => { m[g.key] = g.value; });
  s?.answers.forEach((a) => { m[a.key] = a.value; });
  return m;
}

const fmt = (v: number): string => {
  if (!Number.isFinite(v)) return "?";
  if (v === 0) return "0";
  return String(Number(v.toPrecision(3)));
};
const lab = (sym: string, v: number | undefined | null, unit = ""): string =>
  v === undefined || v === null ? sym : `${sym} = ${fmt(v)}${unit === "" ? "" : ` ${unit}`}`;
const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
const clamp = (v: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, v));
const seg = (p: number, from: number, to: number) => clamp((p - from) / (to - from), 0, 1);
const rad = (d: number) => (d * Math.PI) / 180;
const deg = (r: number) => (r * 180) / Math.PI;
const unit2 = (x: number, y: number): [number, number] => { const l = Math.max(1e-3, Math.hypot(x, y)); return [x / l, y / l]; };

/** Fills in the missing members of u, v, a, t, s (free fall: a = g, s = h) from the three the solver knew. */
function kin(V: Vals, free: boolean): Vals {
  const m: Vals = {};
  for (const k of ["u", "v", "a", "t", "s"]) {
    const src = free ? (k === "s" ? "h" : k === "a" ? "g" : k) : k;
    const sv = V[src];
    if (sv !== undefined) m[k] = sv;
  }
  if (free) {
    if (!("a" in m)) m.a = 9.8;
    if (!("u" in m) && ("v" in m || "t" in m || "s" in m)) m.u = 0;
  }
  for (let i = 0; i < 6; i++) {
    const { u, v, a, t, s } = m;
    if (u !== undefined && a !== undefined && t !== undefined) { if (v === undefined) m.v = u + a * t; if (s === undefined) m.s = u * t + 0.5 * a * t * t; }
    if (u !== undefined && v !== undefined && t !== undefined && t !== 0) { if (a === undefined) m.a = (v - u) / t; if (s === undefined) m.s = ((u + v) / 2) * t; }
    if (u === undefined && v !== undefined && a !== undefined && t !== undefined) m.u = v - a * t;
    if (t === undefined && u !== undefined && v !== undefined && a !== undefined && a !== 0) m.t = (v - u) / a;
    if (s === undefined && u !== undefined && v !== undefined && a !== undefined && a !== 0) m.s = (v * v - u * u) / (2 * a);
    if (v === undefined && u !== undefined && a !== undefined && s !== undefined) { const d = u * u + 2 * a * s; if (d >= 0) m.v = Math.sign(u !== 0 ? u : s) * Math.sqrt(d); }
    if (t === undefined && u !== undefined && v !== undefined && s !== undefined && u + v !== 0) m.t = (2 * s) / (u + v);
    if (a === undefined && u !== undefined && v !== undefined && s !== undefined && s !== 0) m.a = (v * v - u * u) / (2 * s);
    if (u === undefined && a !== undefined && s !== undefined && t !== undefined && t !== 0) m.u = (s - 0.5 * a * t * t) / t;
    if (u === undefined && v !== undefined && a !== undefined && s !== undefined) { const d = v * v - 2 * a * s; if (d >= 0) m.u = Math.sqrt(d); }
  }
  return m;
}

/** Collects SVG elements for one frame. Labels are halo pills that dodge earlier pills. */
class Stage {
  els: ReactNode[] = [];
  private placed: [number, number, number, number][] = [];
  private n = 0;
  readonly numeric: boolean;
  constructor(private V: Vals) { this.numeric = Object.keys(V).length > 0; }
  d = (key: string): number | undefined => this.V[key];
  private key = () => this.n++;

  line(x1: number, y1: number, x2: number, y2: number, c = INK, w = 2.6, a = 1, dash = false) {
    this.els.push(
      <line key={this.key()} x1={x1} y1={y1} x2={x2} y2={y2} stroke={c} strokeWidth={w} strokeOpacity={a} strokeLinecap="round" strokeDasharray={dash ? "7 6" : undefined} />,
    );
  }
  poly(pts: [number, number][], c = INK, w = 2.6) {
    for (let i = 0; i < pts.length - 1; i++) {
      const [ax, ay] = pts[i] as [number, number], [bx, by] = pts[i + 1] as [number, number];
      this.line(ax, ay, bx, by, c, w);
    }
  }
  measure(s: string, size = 18) { return s.length * size * 0.6; }

  arrow(x1: number, y1: number, x2: number, y2: number, c: string, label: string | null = null, w = 3.2, lx = 0, ly = 0, dash = false) {
    const dx = x2 - x1, dy = y2 - y1;
    const len = Math.hypot(dx, dy);
    if (len < 3) return;
    const ux = dx / len, uy = dy / len;
    const hl = Math.min(13, len * 0.7);
    this.line(x1, y1, x2 - ux * hl * 0.5, y2 - uy * hl * 0.5, c, w, 1, dash);
    const pts = `${x2},${y2} ${x2 - ux * hl + uy * hl * 0.45},${y2 - uy * hl - ux * hl * 0.45} ${x2 - ux * hl - uy * hl * 0.45},${y2 - uy * hl + ux * hl * 0.45}`;
    this.els.push(<polygon key={this.key()} points={pts} fill={c} />);
    if (label !== null) {
      const tw = this.measure(label);
      this.text(label, x2 + ux * (Math.abs(ux) * tw / 2 + 9) + lx, y2 + uy * (Math.abs(uy) * 11 + 9) + ly, c);
    }
  }

  text(s: string, cx: number, cy: number, c = INK, size = 18, pill = true) {
    const tw = this.measure(s, size);
    const hh = size + 6;
    const x = clamp(cx - tw / 2, 5, Math.max(5, VW - tw - 9));
    let y = clamp(cy, hh / 2 + 2, VH - hh / 2 - 2);
    const up = y > VH / 2;
    for (let tries = 0; tries < 8 && this.placed.some((r) => x - 4 < r[2] && x + tw + 4 > r[0] && y - hh / 2 < r[3] && y + hh / 2 > r[1]); tries++) {
      y = clamp(y + (up ? -(hh + 1) : hh + 1), hh / 2 + 2, VH - hh / 2 - 2);
    }
    this.placed.push([x - 4, y - hh / 2, x + tw + 4, y + hh / 2]);
    if (pill) this.els.push(<rect key={this.key()} x={x - 4} y={y - hh / 2} width={tw + 8} height={hh} rx={5} fill={PAPER} fillOpacity={0.93} />);
    this.els.push(
      <text key={this.key()} x={x + tw / 2} y={y + size * 0.34} textAnchor="middle" fontSize={size} fontWeight={700} fill={c} fontFamily="inherit">{s}</text>,
    );
  }

  ball(x: number, y: number, r: number, fill = YELLOW) {
    this.els.push(<circle key={this.key()} cx={x} cy={y} r={r} fill={fill} stroke={INK} strokeWidth={2.6} />);
  }
  dot(x: number, y: number, r: number, c = INK) { this.els.push(<circle key={this.key()} cx={x} cy={y} r={r} fill={c} />); }
  rect(x: number, y: number, w: number, h: number, fill: string, rx = 0, stroke = INK, sw = 2.6) {
    this.els.push(<rect key={this.key()} x={x} y={y} width={w} height={h} rx={rx} fill={fill} stroke={stroke} strokeWidth={sw} />);
  }
  path(d: string, fill: string, stroke = INK, sw = 2.8) {
    this.els.push(<path key={this.key()} d={d} fill={fill} stroke={stroke} strokeWidth={sw} strokeLinecap="round" />);
  }

  ground(y: number, x1 = 20, x2 = 580) {
    this.line(x1, y, x2, y, INK, 3);
    for (let x = x1 + 6; x < x2 - 10; x += 22) this.line(x, y, x - 9, y + 9, INK, 2, 0.55);
  }

  bracket(x1: number, y1: number, x2: number, y2: number, label: string, lx = 0, ly = 0) {
    this.line(x1, y1, x2, y2, CD, 2.4, 1, true);
    const vertical = Math.abs(y2 - y1) > Math.abs(x2 - x1);
    for (const [x, y] of [[x1, y1], [x2, y2]] as [number, number][]) {
      if (vertical) this.line(x - 6, y, x + 6, y, CD, 2.4); else this.line(x, y - 6, x, y + 6, CD, 2.4);
    }
    this.text(label, (x1 + x2) / 2 + lx, (y1 + y2) / 2 + ly, CD);
  }

  /** Angles in degrees, clockwise from +x (screen space), like the Android canvas. */
  arc(cx: number, cy: number, r: number, startDeg: number, sweepDeg: number, c: string, w = 2.4, dash = false) {
    if (Math.abs(sweepDeg) >= 359.9) {
      this.els.push(<circle key={this.key()} cx={cx} cy={cy} r={r} fill="none" stroke={c} strokeOpacity={dash ? 0.5 : 1} strokeWidth={w} strokeDasharray={dash ? "6 6" : undefined} />);
      return;
    }
    const a0 = rad(startDeg), a1 = rad(startDeg + sweepDeg);
    const d = `M ${cx + r * Math.cos(a0)} ${cy + r * Math.sin(a0)} A ${r} ${r} 0 ${Math.abs(sweepDeg) > 180 ? 1 : 0} ${sweepDeg > 0 ? 1 : 0} ${cx + r * Math.cos(a1)} ${cy + r * Math.sin(a1)}`;
    this.els.push(<path key={this.key()} d={d} fill="none" stroke={c} strokeWidth={w} strokeLinecap="round" strokeDasharray={dash ? "6 6" : undefined} />);
  }

  grow(x1: number, y1: number, x2: number, y2: number, t: number, c: string, w = 2.6, dash = false) {
    if (t > 0) this.line(x1, y1, lerp(x1, x2, t), lerp(y1, y2, t), c, w, 1, dash);
  }

  draw(topic: NcertTopic, p: number) {
    switch (topic) {
      case "FREE_FALL": this.freeFall(p); break;
      case "PROJECTILE": this.projectile(p); break;
      case "KINEMATICS_1D": this.kinematics(p); break;
      case "SHM_PENDULUM": this.pendulum(p); break;
      case "WORK_ENERGY": this.workEnergy(p); break;
      case "CIRCULAR_MOTION": this.circular(p); break;
      case "OPTICS_MIRROR": this.optics(p, false); break;
      case "OPTICS_LENS": this.optics(p, true); break;
      case "VECTORS": this.vectors(p); break;
    }
  }

  // ---- 1. free fall
  private freeFall(p: number) {
    const m = kin(this.V, true);
    const g = m.a ?? 9.8;
    const u = m.u ?? 0;
    const up = u > 0;
    const gy = 268, r = 14, top = 62, cx = 300;
    this.ground(gy);
    const bottom = gy - r;
    const hm = m.s;
    const tTot = up ? (2 * u) / g : m.t ?? (hm !== undefined ? Math.sqrt((2 * hm) / g) : undefined);
    let y: number;
    let vNow: number | undefined;
    if (up) {
      y = bottom - (bottom - top) * 4 * p * (1 - p);
      vNow = this.numeric ? u * (1 - 2 * p) : undefined;
      this.line(cx - 40, gy - 2, cx - 40, gy - 22, INK, 3);
      this.line(cx - 40, gy - 22, cx - 20, bottom - 4, INK, 3);
      this.ball(cx, y, r);
      if (p < 0.1) this.arrow(cx - 70, bottom + 4, cx - 28, bottom - 8, CF, "F (push at t = 0)", 3.2, -30, 6);
    } else {
      y = top + (bottom - top) * p * p;
      const v0 = Math.abs(u);
      vNow = m.v !== undefined ? v0 + (Math.abs(m.v) - v0) * p : undefined;
      this.line(cx + 110, 24, cx + 24, 40, INK, 3);
      this.line(cx + 24, 40, cx + 10, top - r - 3, INK, 3);
      this.ball(cx, y, r);
    }
    const len = Math.max(18, Math.min(46, gy - y - 4));
    this.arrow(cx, y, cx, y + len, CF, "mg", 3.2, 24, -4);
    this.arrow(cx + 38, y, cx + 38, y + len, CA, `g = ${fmt(g)}`, 3.2, 28);
    const vLen = up ? 16 + 40 * Math.abs(1 - 2 * p) : 10 + 76 * p;
    const vDown = up ? 1 - 2 * p < 0 : true;
    const vy2 = vDown ? y + Math.max(8, Math.min(vLen, gy - y - 4)) : y - vLen;
    this.arrow(cx - 38, y, cx - 38, vy2, CV, lab("v", vNow, "m/s"), 3.2, -34);
    const h0 = up ? bottom : top;
    this.bracket(cx - 130, h0, cx - 130, bottom, lab("h", hm, "m"), -4);
    if (!up) this.line(cx - 130, top, cx - r - 6, top, CD, 1.8, 0.6, true);
    this.text(lab("t", tTot !== undefined ? tTot * p : undefined, "s"), 70, 28);
    this.text("a_y = -g (only mg acts)", 470, 28, CF, 16);
  }

  // ---- 2. projectile
  private projectile(p: number) {
    const u = this.d("u"), th = this.d("theta"), tf = this.d("T"), rr = this.d("R"), hh = this.d("H");
    const thd = th ?? 45;
    const thr = rad(clamp(thd, 15, 75));
    const rPx = Math.min(400, (130 * 4) / Math.tan(thr));
    const hPx = Math.min(200, ((rPx * Math.tan(thr)) / 4) * 2); // vertical exaggeration so arc fills ~2/3 of card
    const x0 = 96, baseY = 236, gy = 262;
    this.ground(gy);
    const launch = seg(p, 0, 0.12);
    const tau = seg(p, 0.12, 1);
    const handX = lerp(40, x0, launch), handY = lerp(222, baseY, launch);
    this.els.push(<circle key="head" cx={58} cy={200} r={9} fill="none" stroke={INK} strokeWidth={2.8} />);
    this.line(58, 209, 58, 240, INK, 3);
    this.line(58, 240, 48, gy, INK, 3); this.line(58, 240, 68, gy, INK, 3);
    this.line(58, 216, 44, 232, INK, 3);
    this.line(58, 216, handX, handY, INK, 3);
    this.line(x0, baseY, x0 + rPx, baseY, CD, 1.8, 0.55, true);
    for (let i = 0; i < 40; i += 2) {
      const t0 = i / 40, t1 = (i + 1) / 40;
      this.line(x0 + rPx * t0, baseY - 4 * hPx * t0 * (1 - t0), x0 + rPx * t1, baseY - 4 * hPx * t1 * (1 - t1), INK, 2.4, 0.55);
    }
    const bx = x0 + rPx * tau;
    const by = baseY - 4 * hPx * tau * (1 - tau);
    const uL = 64;
    const ux = uL * Math.cos(thr), uy = uL * Math.sin(thr);
    if (p >= 0.12) {
      this.arrow(x0, baseY, x0 + ux, baseY - uy, CV, lab("u", u, "m/s"), 3.2, 8, -4);
      this.arrow(x0, baseY, x0 + ux, baseY, CV, lab("u_x = u cosθ", u === undefined ? undefined : u * Math.cos(rad(thd))), 2.2, 0, 20, true);
      this.arrow(x0, baseY, x0, baseY - uy, CV, lab("u_y = u sinθ", u === undefined ? undefined : u * Math.sin(rad(thd))), 2.2, -52, 0, true);
      this.arc(x0, baseY, 30, -deg(thr), deg(thr), CV, 2.2);
      this.text(lab("θ", th, "°"), x0 + 52, baseY - 12, CV);
    } else {
      this.arrow(handX - 44, handY + 6, handX - 4, handY + 1, CF, "F (hand push)", 3.2, 0, 6);
    }
    if (p < 0.12) this.ball(handX, handY, 8); else this.ball(bx, by, 8);
    if (p >= 0.12) {
      const vx = u === undefined ? undefined : u * Math.cos(rad(thd));
      const vy = u === undefined ? undefined : u * Math.sin(rad(thd)) * (1 - 2 * tau);
      this.arrow(bx, by, bx + 46, by, CV, lab("v_x", vx), 2.8);
      this.arrow(bx, by, bx, by - ((46 * (1 - 2 * tau) * Math.sin(thr)) / 0.9), CV, lab("v_y", vy), 2.8);
      this.arrow(bx, by, bx, by + 38, CF, "mg (F_net)", 3, 36);
    }
    if (tau >= 0.5) { const ax = x0 + rPx / 2; this.bracket(ax, baseY, ax, baseY - hPx, lab("H", hh, "m"), 34); }
    if (tau > 0) this.bracket(x0, 280, bx, 280, tau >= 0.99 ? lab("R", rr, "m") : "R");
    this.text(tau >= 0.99 ? lab("T (flight)", tf, "s") : lab("t", tf === undefined ? undefined : tf * tau, "s"), 500, 28);
    this.text("In flight only mg acts: a_y = -g", 440, 52, CF, 16);
  }

  // ---- 3. kinematics 1D
  private kinematics(p: number) {
    const m = kin(this.V, false);
    const uu = m.u ?? 0;
    const aa = m.a ?? (this.numeric ? 0 : 1.5);
    let tt = m.t ?? 2;
    if (tt <= 0) tt = 2;
    if (aa < 0 && uu > 0) tt = Math.min(tt, -uu / aa);
    const tNow = tt * p;
    const dist = uu * tNow + 0.5 * aa * tNow * tNow;
    const dTot = uu * tt + 0.5 * aa * tt * tt;
    const f = Math.abs(dTot) < 1e-6 ? p : clamp(dist / dTot, 0, 1);
    const x0 = 70, ty = 242;
    const x = x0 + 330 * f;
    this.line(30, ty, 570, ty, INK, 3);
    this.line(x0, ty - 70, x0, ty + 18, CD, 1.8, 0.6, true);
    this.rect(x, 206, 72, 26, YELLOW, 5);
    this.poly([[x + 14, 206], [x + 22, 190], [x + 50, 190], [x + 60, 206]]);
    this.ball(x + 16, 236, 7, PAPER); this.ball(x + 56, 236, 7, PAPER);
    const cx = x + 36;
    const vNow = uu + aa * tNow;
    const vMax = Math.max(Math.abs(uu), Math.abs(m.v ?? 0), 0.1);
    const vLen = 14 + (76 * Math.abs(vNow)) / vMax;
    const uLen = this.numeric ? 14 + (76 * Math.abs(uu)) / vMax : 70;
    if (uu !== 0 || !this.numeric) this.arrow(x0, 130, x0 + uLen, 130, CV, lab("u", m.u, "m/s"), 2.4, 0, 2);
    this.arrow(cx, 168, cx + vLen, 168, CV, lab("v", this.numeric ? vNow : undefined, "m/s"));
    const dirA = aa >= 0 ? 1 : -1;
    const aLen = this.numeric ? 20 + 36 * Math.min(1, Math.abs(aa) / 10) : 52;
    this.arrow(cx, 144, cx + dirA * aLen, 144, CA, lab("a", m.a, "m/s²"));
    const fx = dirA > 0 ? x + 74 : x - 2;
    this.arrow(fx, 219, fx + dirA * 54, 219, CF, "F_net = ma");
    this.bracket(x0, 266, x, 266, lab("s", this.numeric ? dist : undefined, "m"));
    this.text(lab("t", this.numeric ? tNow : undefined, "s"), 520, 28);
    this.text(aa < 0 ? "braking: a opposes v" : "speeding up: a along v", 230, 28, CA, 16);
  }

  // ---- 4. pendulum
  private pendulum(p: number) {
    const th0d = clamp(this.d("theta0") ?? 28, 8, 60);
    const th0 = rad(th0d);
    const w = 2 * Math.PI * 0.85;
    const th = th0 * Math.cos(w * p);
    const rate = -th0 * w * Math.sin(w * p);
    const px = 300, py = 40, len = 190, mg = 58;
    this.line(220, py - 6, 380, py - 6, INK, 3.4);
    for (let i = 0; i < 8; i++) this.line(228 + i * 20, py - 6, 218 + i * 20, py - 16, INK, 2, 0.55);
    this.line(px, py, px, py + len + 24, INK, 1.8, 0.5, true);
    this.arc(px, py, len, 90 - th0d, 2 * th0d, INK, 1.8, true);
    const bx = px + len * Math.sin(th), by = py + len * Math.cos(th);
    this.line(px, py, bx, by, INK, 3);
    this.dot(px, py, 4);
    const thDeg = deg(th);
    this.arc(px, py, 46, Math.min(90, 90 - thDeg), Math.abs(thDeg), CD, 2.4);
    this.text(lab("θ", this.d("theta0") !== undefined ? Math.abs(thDeg) : undefined, "°"), px + Math.sign(thDeg) * 22 + 8, py + 66, CD);
    this.text(lab("L", this.d("L"), "m"), (px + bx) / 2 - 34 * (thDeg >= 0 ? 1 : -1) - 4, (py + by) / 2, CD);
    const cs = Math.cos(th), sn = Math.sin(th), sg = th >= 0 ? 1 : -1;
    const tx = -sg * cs, tyv = sg * sn;
    const tension = mg * (3 * cs - 2 * Math.cos(th0));
    this.arrow(bx, by, bx, by + mg, CF, "mg", 3.2, 18);
    this.arrow(bx, by, bx + sn * mg * cs, by + cs * mg * cs, CF, "mg cosθ", 2.2, 8, 4, true);
    this.arrow(bx, by, bx + tx * mg * Math.abs(sn), by + tyv * mg * Math.abs(sn), CF, "mg sinθ", 2.4, 0, 8, true);
    this.arrow(bx, by, bx - sn * tension, by - cs * tension, CF, "T (tension)", 3, -26);
    const sp = Math.sqrt(Math.max(0, Math.cos(th) - Math.cos(th0))) / Math.sqrt(Math.max(1e-6, 1 - Math.cos(th0)));
    if (sp > 0.05) {
      const dirV = rate >= 0 ? 1 : -1;
      const vl = 14 + 44 * sp;
      const ox = bx - sn * 22, oy = by - cs * 22;
      this.arrow(ox, oy, ox + dirV * cs * vl, oy - dirV * sn * vl, CV, "v", 2.8);
    }
    this.ball(bx, by, 12);
    this.text(lab("T period", this.d("T"), "s"), 90, 28);
    this.text("Net: mg sinθ restores, T balances mg cosθ", 440, 288, CF, 13);
  }

  // ---- 5. work, energy, power
  private workEnergy(p: number) {
    const fall = this.d("h") !== undefined && !(this.d("F") !== undefined && this.d("d") !== undefined);
    const q = p * p;
    const mm = this.d("m"), hv = this.d("h"), ff = this.d("F"), dd = this.d("d");
    const mgh = mm !== undefined && hv !== undefined ? mm * 9.8 * hv : undefined;
    const fd = ff !== undefined && dd !== undefined ? ff * dd : undefined;
    const e = fall ? this.d("PE") ?? this.d("KE") ?? mgh : this.d("W") ?? this.d("KE") ?? fd;
    if (fall) {
      const gy = 268, s = 36, top = 50;
      this.ground(gy);
      const y = top + (gy - s - top) * q;
      this.rect(150, y, s, s, YELLOW);
      this.text("m", 168, y + s / 2, INK, 15, false);
      this.arrow(168, y + s, 168, Math.min(gy - 2, y + s + 44), CF, "mg", 3.2, 22);
      this.arrow(128, y + s / 2, 128, y + s / 2 + 14 + 40 * p, CV, "v", 3.2, -16);
      this.bracket(96, top, 96, gy, lab("h", hv, "m"), -10);
    } else {
      const ty = 232;
      this.line(30, ty, 410, ty, INK, 3);
      const x = 100 + 220 * q;
      this.rect(x, ty - 40, 60, 40, YELLOW);
      this.arrow(x - 64, ty - 20, x - 2, ty - 20, CF, lab("F", ff, "N"), 3.2, 0, -22);
      this.arrow(x + 30, ty - 56, x + 30 + 14 + 50 * p, ty - 56, CV, "v", 3.2, 0, -6);
      this.bracket(100, 262, x, 262, lab("s", dd, "m"));
    }
    const keF = q, peF = fall ? 1 - q : 0;
    const base = 250, hMax = 150;
    for (const [bx, f, col, name] of [[448, keF, TEAL, "KE"], [522, peF, YELLOW, "PE"]] as [number, number, string, string][]) {
      this.els.push(<rect key={`g${name}`} x={bx} y={base - hMax} width={48} height={hMax} fill="none" stroke={INK} strokeOpacity={0.35} strokeWidth={1.8} />);
      this.rect(bx, base - hMax * f, 48, hMax * f, col, 0, INK, 2.4);
      this.text(name, bx + 24, base + 16);
      if (this.numeric && e !== undefined) this.text(`${fmt(e * f)} J`, bx + 24, base - hMax - 12, INK, 16);
    }
    this.text(lab("E", e, "J"), 500, 28);
    const w = this.d("W") ?? fd;
    const pw = this.d("P") ?? (w !== undefined && this.d("t") !== undefined ? w / (this.d("t") as number) : undefined);
    if (!fall) this.text(lab("W = F s", w, "J"), 90, 28);
    this.text(lab("P = W/t", pw, "W"), 300, 28);
  }

  // ---- 6. circular motion
  private circular(p: number) {
    const cx = 220, cy = 154, r = 96;
    const phi = 2 * Math.PI * 1.25 * p;
    const bx = cx + r * Math.cos(phi), by = cy - r * Math.sin(phi);
    const tx = -Math.sin(phi), ty = -Math.cos(phi);
    const ix = -Math.cos(phi), iy = Math.sin(phi);
    this.arc(cx, cy, r, 0, 360, INK, 2, true);
    this.dot(cx, cy, 4);
    this.line(cx, cy, bx, by, CD, 2.6);
    this.text(lab("r", this.d("r"), "m"), cx + (bx - cx) * 0.45 + ty * -16, cy + (by - cy) * 0.45 + tx * 16, CD);
    this.arc(cx, cy, 24, -20, 280, CV, 2.4);
    this.arrow(cx + 24 * Math.cos(rad(260)), cy + 24 * Math.sin(rad(260)), cx + 24 * Math.cos(rad(270)) + 6, cy + 24 * Math.sin(rad(270)) - 1, CV, null, 2.4);
    this.text(lab("ω", this.d("omega"), "rad/s"), cx, cy + 40, CV);
    this.arrow(bx, by, bx + tx * 62, by + ty * 62, CV, lab("v", this.d("v"), "m/s"));
    this.arrow(bx + tx * 8, by + ty * 8, bx + tx * 8 + ix * 50, by + ty * 8 + iy * 50, CA, lab("a_c", this.d("ac"), "m/s²"), 3.2, -8);
    this.arrow(bx - tx * 8, by - ty * 8, bx - tx * 8 + ix * 74, by - ty * 8 + iy * 74, CF, lab("F_c", this.d("Fc"), "N"), 3.2, 8);
    this.ball(bx, by, 10);
    this.text("F_c = mv²/r", 480, 90, CF);
    this.text("a_c = v²/r", 480, 122, CA);
    this.text("v = ωr", 480, 154, CV);
    if (this.d("T") !== undefined || !this.numeric) this.text(lab("T", this.d("T"), "s"), 480, 186);
    if (this.d("m") !== undefined) this.text(lab("m", this.d("m"), "kg"), 480, 218);
  }

  // ---- 7 & 8. mirrors and lenses (Cartesian sign convention, same as the solver)
  private optics(p: number, lens: boolean) {
    const u0 = this.d("u"), f0 = this.d("f");
    const f = f0 ?? (lens ? 15 : -10);
    const u = (u0 ?? -30) > 0 ? -(u0 ?? -30) : u0 ?? -30;
    const v = this.d("v") ?? (() => { const den = lens ? 1 / f + 1 / u : 1 / f - 1 / u; return Math.abs(den) < 1e-9 ? 1e6 : 1 / den; })();
    const mag = this.d("m") ?? (lens ? v / u : -v / u);
    const axis = 150;
    const pole = lens ? 300 : 470;
    const leftN = Math.max(Math.abs(u), v < 0 ? Math.abs(v) : 0, lens ? Math.abs(f) : 2 * Math.abs(f));
    const rightN = Math.max(v > 0 ? v : 0, lens ? Math.abs(f) : 0);
    const room = lens ? 250 : 400, rroom = lens ? 250 : 80;
    const sc = Math.min(room / leftN, rightN > 0 ? rroom / rightN : Number.MAX_VALUE);
    const xo = pole + u * sc, xi = pole + v * sc;
    const ho = 54;
    const hi = clamp(mag * ho, -100, 100);
    this.line(24, axis, 576, axis, INK, 2, 0.7);
    if (lens) {
      const d = f > 0
        ? `M ${pole} 56 Q ${pole + 26} ${axis} ${pole} 244 Q ${pole - 26} ${axis} ${pole} 56 Z`
        : `M ${pole - 16} 56 L ${pole + 16} 56 Q ${pole + 2} ${axis} ${pole + 16} 244 L ${pole - 16} 244 Q ${pole - 2} ${axis} ${pole - 16} 56 Z`;
      this.path(d, "rgba(46,196,182,0.35)");
    } else {
      const bow = f < 0 ? 16 : -16;
      this.els.push(<path key="mir" d={`M ${pole - bow} 56 Q ${pole + bow} ${axis} ${pole - bow} 244`} fill="none" stroke={INK} strokeWidth={3.6} strokeLinecap="round" />);
      for (let i = 0; i <= 8; i++) {
        const yy = 62 + i * 22.5, t = (yy - 56) / 188;
        const xx = pole - bow + 2 * bow * 2 * t * (1 - t);
        this.line(xx, yy, xx + 9, yy + 9, INK, 2, 0.55);
      }
    }
    const tick = (x: number, name: string) => { this.line(x, axis - 6, x, axis + 6, INK, 2.4); this.text(name, x, axis + 20, INK, 15); };
    tick(pole, lens ? "O" : "P");
    if (lens) { tick(pole + f * sc, "F₂"); tick(pole - f * sc, "F₁"); } else { tick(pole + f * sc, "F"); tick(pole + 2 * f * sc, "C"); }
    const a1 = seg(p, 0, 0.15);
    if (a1 > 0) this.arrow(xo, axis, xo, axis - ho * a1, INK, a1 > 0.99 ? "object" : null, 3.6, 0, -2);
    const tipY = axis - ho;
    const real = lens ? v > 0 : v < 0;
    const s1 = seg(p, 0.15, 0.45), s2 = seg(p, 0.45, 0.8), s3 = seg(p, 0.8, 1);
    this.grow(xo, tipY, pole, tipY, s1, CD);
    this.grow(xo, tipY, pole, axis, s1, CD);
    const iy = axis - hi;
    if (real) {
      this.grow(pole, tipY, xi, iy, s2, CD);
      this.grow(pole, axis, xi, iy, s2, CD);
    } else {
      const d1 = unit2(pole - xi, tipY - iy), d2 = unit2(pole - xi, axis - iy);
      const l = 150;
      this.grow(pole, tipY, pole + d1[0] * l, tipY + d1[1] * l, s2, CD);
      this.grow(pole, axis, pole + d2[0] * l, axis + d2[1] * l, s2, CD);
      this.grow(pole, tipY, xi, iy, s2, CD, 1.8, true);
      this.grow(pole, axis, xi, iy, s2, CD, 1.8, true);
    }
    if (s3 > 0) this.arrow(xi, axis, xi, axis - hi * s3, INK, s3 > 0.99 ? (real ? "image (real)" : "image (virtual)") : null, 3.6, 0, hi < 0 ? 6 : -2, !real);
    this.bracket(xo, 268, pole, 268, lab("u", u0));
    this.bracket(pole, 286, xi, 286, lab("v", this.d("v") ?? (this.numeric ? v : undefined)));
    this.bracket(pole, 250, pole + f * sc, 250, lab("f", f0));
    this.text(lab("m", this.numeric ? mag : undefined), 80, 28);
    this.text(real ? `real, ${mag < 0 ? "inverted" : "erect"}` : "virtual, erect", 230, 28, CD, 16);
    this.text(lens ? "1/v - 1/u = 1/f" : "1/v + 1/u = 1/f", 470, 28, CD, 16);
  }

  // ---- 9. vectors
  private vectors(p: number) {
    const a = this.d("A") ?? 3, b = this.d("B") ?? 2, ang = this.d("angle") ?? 60;
    const c = Math.cos(rad(ang)), s = Math.sin(rad(ang));
    const bxv = b * c, byv = b * s, rx = a + bxv, ry = byv;
    const minx = Math.min(0, bxv, rx), maxx = Math.max(a, bxv, rx), miny = Math.min(0, ry), maxy = Math.max(0, byv, ry);
    const sc = Math.min(380 / Math.max(maxx - minx, 1e-3), 170 / Math.max(maxy - miny, 1e-3));
    const o0x = 60 - minx * sc + (380 - (maxx - minx) * sc) / 2;
    const o0y = 252 + miny * sc;
    const X = (x: number) => o0x + x * sc, Y = (y: number) => o0y - y * sc;
    this.arrow(30, o0y, 450, o0y, INK, "x", 2.2, 0, -6);
    this.arrow(o0x, 276, o0x, 28, INK, "y", 2.2, 12);
    const sA = seg(p, 0, 0.3), sB = seg(p, 0.3, 0.6), sP = seg(p, 0.6, 0.8), sR = seg(p, 0.8, 1);
    if (sA > 0) this.arrow(X(0), Y(0), X(a * sA), Y(0), CV, sA > 0.99 ? lab("A", this.d("A")) : null, 3.6, 0, 12);
    if (sB > 0) this.arrow(X(0), Y(0), X(bxv * sB), Y(byv * sB), CV, sB > 0.99 ? lab("B", this.d("B")) : null, 3.6);
    if (sP > 0) {
      this.arrow(X(a), Y(0), X(a + bxv * sP), Y(byv * sP), CV, null, 2, 0, 0, true);
      this.arrow(X(bxv), Y(byv), X(bxv + a * sP), Y(byv), CV, null, 2, 0, 0, true);
    }
    if (sB > 0.99) {
      this.arc(X(0), Y(0), 34, -ang, ang, CD, 2.4);
      this.text(lab("θ", this.d("angle"), "°"), X(0) + 54 * Math.cos(rad(ang / 2)) + 14, Y(0) - 54 * Math.sin(rad(ang / 2)) - 4, CD);
    }
    if (sR > 0) {
      const ex = X(rx * sR), ey = Y(ry * sR);
      this.line(X(0), Y(0), ex, ey, YELLOW, 9);
      this.arrow(X(0), Y(0), ex, ey, INK, sR > 0.99 ? lab("R", this.d("R")) : null, 4.6, 4, -8);
      this.line(ex, Y(0), ex, ey, CD, 1.8, 0.6, true);
      this.line(X(0), ey, ex, ey, CD, 1.8, 0.6, true);
      if (sR > 0.99) {
        const alpha = deg(Math.atan2(ry, rx));
        this.arc(X(0), Y(0), 62, -alpha, alpha, CD, 2.4);
        this.text(lab("α", this.d("alpha"), "°"), X(0) + 92, Y(0) - 12, CD);
        this.text("R_x", X(rx), Y(0) + 18, CD, 16);
        this.text("R_y", X(0) - 24, Y(ry), CD, 16);
      }
    }
    this.text("R² = A² + B² + 2AB cosθ", 480, 60, INK, 16);
    this.text("tan α = B sinθ / (A + B cosθ)", 480, 86, INK, 13);
  }
}

const LEGEND: { c: string; t: string }[] = [
  { c: CF, t: "Force: mg, T, F, ma" },
  { c: CV, t: "Velocity: u, v" },
  { c: CA, t: "Acceleration: a, g" },
  { c: CD, t: "Dimensions: s, H, R, f, r" },
];

export function PhysicsScenePlayer({ topic, solution = null, autoPlay = true }: { topic: NcertTopic; solution?: VerifiedSolution | null; autoPlay?: boolean }) {
  const vals = useMemo(() => sceneValues(solution), [solution]);
  const calm = typeof window !== "undefined" && typeof window.matchMedia === "function" && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const startPlaying = autoPlay && !calm;
  const [progress, setProgress] = useState(startPlaying ? 0 : 1);
  const [playing, setPlaying] = useState(startPlaying);
  const pRef = useRef(startPlaying ? 0 : 1);

  useEffect(() => {
    pRef.current = startPlaying ? 0 : 1;
    setProgress(pRef.current);
    setPlaying(startPlaying);
  }, [topic, vals, startPlaying]);

  useEffect(() => {
    if (!playing) return;
    if (pRef.current >= 1) pRef.current = 0;
    let raf = 0;
    let last = performance.now();
    const tick = (now: number) => {
      pRef.current = Math.min(1, pRef.current + (now - last) / DURATION_MS);
      last = now;
      setProgress(pRef.current);
      if (pRef.current >= 1) setPlaying(false); else raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [playing]);

  const els = useMemo(() => { const s = new Stage(vals); s.draw(topic, progress); return s.els; }, [vals, topic, progress]);
  const chips = solution ? [...solution.givens, ...solution.answers].filter((a) => a.display.trim() !== "") : [];

  return (
    <section className="phys-player" aria-label={`Animated physics diagram: ${NCERT_TOPICS[topic]}`}>
      <svg viewBox={`0 0 ${VW} ${VH}`} role="img" aria-label={`Physics diagram for ${NCERT_TOPICS[topic]}. Use play, replay or the slider.`}>
        {els}
      </svg>
      <div className="phys-controls">
        <button type="button" className="btn secondary" onClick={() => { if (playing) setPlaying(false); else { if (pRef.current >= 1) pRef.current = 0; setPlaying(true); } }}>
          {playing ? "Pause" : "Play"}
        </button>
        <button type="button" className="btn secondary" onClick={() => { pRef.current = 0; setProgress(0); setPlaying(true); }}>Replay</button>
        <input
          type="range" min={0} max={1} step={0.001} value={progress} aria-label="Timeline scrubber"
          onChange={(e) => { setPlaying(false); pRef.current = Number(e.target.value); setProgress(pRef.current); }}
        />
      </div>
      <ul className="phys-legend" aria-label="Colour key">
        {LEGEND.map((l) => (
          <li key={l.t}><span className="phys-swatch" style={{ background: l.c }} aria-hidden="true" />{l.t}</li>
        ))}
      </ul>
      {chips.length > 0 && (
        <>
          <p className="phys-values-title">Values in diagram</p>
          <ul className="phys-chips">
            {chips.map((a, i) => <li key={`${a.key}${i}`}>{a.label}: {a.display}</li>)}
          </ul>
        </>
      )}
    </section>
  );
}
