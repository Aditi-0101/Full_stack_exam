import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, Headphones, Radio, ShieldCheck, Sliders, Users } from 'lucide-react';
import { useAuthStore } from '../store/useAuthStore';

export function LandingPage() {
  const { user } = useAuthStore();
  const navigate = useNavigate();
  const [joinCode, setJoinCode] = useState('');

  const handleQuickJoin = (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = joinCode.trim();
    if (!cleaned) return;
    if (!user) {
      navigate('/login', { state: { from: `/dashboard?code=${encodeURIComponent(cleaned)}` } });
      return;
    }
    navigate(`/dashboard?code=${encodeURIComponent(cleaned)}`);
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:py-20">
      <div className="grid items-center gap-12 lg:grid-cols-12">
        <div className="lg:col-span-7">
          <div className="inline-flex items-center gap-2 rounded-full border border-border bg-surface px-3 py-1 text-xs font-medium text-accent">
            <Radio className="h-3.5 w-3.5" />
            <span>Server-Authoritative Real-Time Audio Sync</span>
          </div>
          <h1 className="mt-5 text-4xl font-bold tracking-tight text-white sm:text-5xl">
            Listen together, frame-accurate across every device.
          </h1>
          <p className="mt-4 max-w-2xl text-base leading-relaxed text-slate-400 sm:text-lg">
            Create private or public listening rooms, build collaborative queues, vote to skip, and stay synchronized
            to the millisecond using NTP-style clock estimation and adaptive drift correction.
          </p>

          <div className="mt-8 flex flex-wrap items-center gap-3">
            <Link
              to={user ? '/dashboard?create=1' : '/register'}
              className="inline-flex items-center gap-2 rounded-lg bg-accent px-5 py-2.5 text-sm font-semibold text-black transition hover:bg-accent-hover"
            >
              <span>{user ? 'Create a Room' : 'Create Room Free'}</span>
              <ArrowRight className="h-4 w-4" />
            </Link>
            <form onSubmit={handleQuickJoin} className="flex items-center gap-2">
              <input
                type="text"
                value={joinCode}
                onChange={(e) => setJoinCode(e.target.value.toUpperCase())}
                placeholder="Enter room code"
                maxLength={16}
                className="w-40 rounded-lg border border-border bg-surface px-3 py-2.5 font-mono text-sm text-white placeholder:text-slate-500 focus:border-accent focus:outline-none"
              />
              <button
                type="submit"
                className="rounded-lg border border-border bg-elevated px-4 py-2.5 text-sm font-semibold text-white transition hover:border-slate-500"
              >
                Join Room
              </button>
            </form>
          </div>
        </div>

        <div className="lg:col-span-5">
          <div className="rounded-2xl border border-border bg-surface p-6 shadow-2xl">
            <div className="flex items-center justify-between border-b border-border pb-4">
              <div>
                <div className="text-xs font-medium uppercase tracking-wider text-slate-400">Live Architecture</div>
                <div className="mt-0.5 text-base font-semibold text-white">Synchronization Engine</div>
              </div>
              <span className="rounded-full bg-accent/15 px-2.5 py-1 font-mono text-xs font-medium text-accent">
                &lt; 80ms tolerance
              </span>
            </div>
            <div className="mt-5 space-y-4 text-sm">
              <div className="flex items-start gap-3">
                <div className="rounded-lg bg-elevated p-2 text-accent">
                  <Headphones className="h-4 w-4" />
                </div>
                <div>
                  <div className="font-medium text-white">Clock Offset Ping-Pong</div>
                  <div className="text-xs text-slate-400">
                    Measures RTT and server clock offset over authenticated STOMP frames before seeking.
                  </div>
                </div>
              </div>
              <div className="flex items-start gap-3">
                <div className="rounded-lg bg-elevated p-2 text-indigo-400">
                  <Sliders className="h-4 w-4" />
                </div>
                <div>
                  <div className="font-medium text-white">Adaptive Drift Correction</div>
                  <div className="text-xs text-slate-400">
                    Gently nudges playbackRate for small drift and reserves hard seeks for large jumps.
                  </div>
                </div>
              </div>
              <div className="flex items-start gap-3">
                <div className="rounded-lg bg-elevated p-2 text-amber-400">
                  <Users className="h-4 w-4" />
                </div>
                <div>
                  <div className="font-medium text-white">Role-Based Room Control</div>
                  <div className="text-xs text-slate-400">
                    Host, DJ, Listener, and Admin permissions enforced in Spring Security and MySQL transactions.
                  </div>
                </div>
              </div>
              <div className="flex items-start gap-3">
                <div className="rounded-lg bg-elevated p-2 text-emerald-400">
                  <ShieldCheck className="h-4 w-4" />
                </div>
                <div>
                  <div className="font-medium text-white">Late-Join & Reconnect Recovery</div>
                  <div className="text-xs text-slate-400">
                    Monotonic sequence numbers prevent stale updates and recover exact position on join.
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <section className="mt-16 border-t border-border pt-12">
        <h2 className="text-xl font-semibold text-white">How It Works</h2>
        <div className="mt-6 grid gap-6 md:grid-cols-3">
          {[
            {
              step: '01',
              title: 'Create or Join a Room',
              desc: 'Launch a public session or an invite-only private room with an 8-character room code or invitation link.',
            },
            {
              step: '02',
              title: 'Queue Legal Audio Together',
              desc: 'Pick from hosted studio loops, upload your own audio files, or register licensed stream URLs with collaborative reordering.',
            },
            {
              step: '03',
              title: 'Stay Locked in Sync',
              desc: 'The server owns the canonical timeline and sequence number; every connected browser tracks drift in real time.',
            },
          ].map((item) => (
            <div key={item.step} className="rounded-xl border border-border bg-surface p-5">
              <div className="font-mono text-xs font-semibold text-accent">STEP {item.step}</div>
              <h3 className="mt-2 text-base font-semibold text-white">{item.title}</h3>
              <p className="mt-1.5 text-sm text-slate-400">{item.desc}</p>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
