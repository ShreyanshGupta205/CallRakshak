import { useEffect, useRef, useState, type CSSProperties, type ReactNode } from "react";
import {
  ArrowDown,
  ArrowUpRight,
  AudioLines,
  Check,
  Cpu,
  Crop,
  Download,
  GitCompareArrows,
  Image as ImageIcon,
  MessageSquareWarning,
  Moon,
  Pause,
  Phone,
  Play,
  Scale,
  ShieldAlert,
  ShieldCheck,
  Sun,
  X,
} from "lucide-react";
import gsap from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { DrawSVGPlugin } from "gsap/DrawSVGPlugin";
import { MotionPathPlugin } from "gsap/MotionPathPlugin";
import { useGSAP } from "@gsap/react";
import {
  callRakshakCards,
  stackLayers,
  type CallRakshakCard,
  type StackLayer,
} from "../data/callrakshakCards";
import { DEMO_SAMPLES, analyzeHinglishSample } from "../data/hinglishDemoEngine";

gsap.registerPlugin(useGSAP, ScrollTrigger, DrawSVGPlugin, MotionPathPlugin);

const REPO_URL = "https://github.com/ShreyanshGupta205/CallRakshak";
const RELEASES_URL = "https://github.com/ShreyanshGupta205/CallRakshak/releases/tag/v1.0.0";
const DOWNLOAD_URL = "https://github.com/ShreyanshGupta205/CallRakshak/releases/download/v1.0.0/app-debug.apk";

function GithubIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={2}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M15 22v-4a4.8 4.8 0 0 0-1-3.5c3 0 6-2 6-5.5.08-1.25-.27-2.48-1-3.5.28-1.15.28-2.35 0-3.5 0 0-1 0-3 1.5-2.64-.5-5.36-.5-8 0C6 2 5 2 5 2c-.3 1.15-.3 2.35 0 3.5A5.403 5.403 0 0 0 4 9c0 3.5 3 5.5 6 5.5-.39.49-.68 1.05-.85 1.65-.17.6-.22 1.23-.15 1.85v4" />
      <path d="M9 18c-4.51 2-5-2-7-2" />
    </svg>
  );
}

type Theme = "light" | "dark";

function usePreviewTheme(defaultTheme: Theme) {
  const [theme, setTheme] = useState<Theme>(() => {
    const requested = new URLSearchParams(
      typeof location === "undefined" ? "" : location.search
    ).get("theme");
    return requested === "light" || requested === "dark" ? requested : defaultTheme;
  });

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
  }, [theme]);

  return {
    theme,
    toggleTheme: () => setTheme((current) => (current === "dark" ? "light" : "dark")),
  };
}

function ThemeToggle({ theme, toggleTheme }: ReturnType<typeof usePreviewTheme>) {
  return (
    <button
      type="button"
      className="preview-icon-button"
      aria-label={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
      onClick={toggleTheme}
    >
      {theme === "dark" ? <Sun aria-hidden="true" /> : <Moon aria-hidden="true" />}
    </button>
  );
}

function PreviewDialog({
  label,
  onClose,
  children,
}: {
  label: string;
  onClose: () => void;
  children: ReactNode;
}) {
  const dialog = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    return () => element?.close();
  }, []);

  function close() {
    dialog.current?.close();
    onClose();
  }

  return (
    <dialog
      ref={dialog}
      className="preview-dialog"
      aria-label={label}
      onCancel={(event) => {
        event.preventDefault();
        close();
      }}
      onClick={(event) => {
        if (event.target === event.currentTarget) close();
      }}
    >
      <div className="preview-dialog-inner">
        <button
          type="button"
          className="preview-icon-button preview-close"
          aria-label="Close dialog"
          onClick={close}
        >
          <X aria-hidden="true" />
        </button>
        {children}
      </div>
    </dialog>
  );
}

export function CallRakshakLandingPage() {
  const cards = callRakshakCards;
  const editorial = cards[12];
  const question = cards[7];
  const result = cards[4];

  const galleryRows = [
    [cards[0], cards[1], cards[2], cards[3], cards[5], cards[6], cards[8]],
    [cards[12], cards[4], cards[7], cards[9], cards[10], cards[11]],
  ];

  const mosaic = [
    [cards[5], cards[7], cards[3], cards[1]],
    [cards[8], cards[0], cards[10], cards[4]],
    [cards[2], cards[6], cards[9], cards[11]],
  ];

  const categoryIcons = {
    Dialer: Phone,
    "VoIP AI": Cpu,
    Safety: ShieldCheck,
  };

  const features = [
    {
      title: "Genuine Android dialer.",
      description:
        "Full SIM calling via Android Telecom (ROLE_DIALER + ROLE_CALL_SCREENING): local spam & STIR/SHAKEN screening, 140xx/1600xx rules, and Mid-Call Scam Check.",
      icon: Phone,
    },
    {
      title: "On-device VoIP & Mic AI.",
      description:
        "LiveKit VoIP calls & single-phone Live Mic AI Check run offline Whisper Tiny INT8, Silero VAD, and our 12-category Hinglish engine with zero cloud uploads.",
      icon: ShieldAlert,
    },
    {
      title: "Share-to-scan messages.",
      description:
        "Share or paste suspicious texts and links to check for urgency, impersonation, OTP/PIN traps, and risky URLs completely offline.",
      icon: MessageSquareWarning,
    },
  ];

  const waves = [
    {
      layout: "wide",
      box: "0 0 1120 390",
      path: "M -20 190 C 60 190 66 134 140 134 S 300 234 420 234 S 582 114 700 114 S 864 214 980 214 S 1080 170 1140 170",
    },
    {
      layout: "phone",
      box: "0 0 400 560",
      path: "M -16 150 C 35 150 45 110 100 110 S 245 175 300 175 C 425 175 420 390 300 390 S 155 335 100 335 C 10 335 -5 470 50 520",
    },
  ];

  const waveform = [
    5, 11, 18, 9, 22, 15, 8, 24, 30, 16, 23, 11, 20, 28, 16, 9, 21, 32, 19, 25, 14, 7, 15, 23,
    12, 29, 18, 8, 20, 13, 6, 11,
  ];

  const theme = usePreviewTheme("light");
  const [selected, setSelected] = useState<CallRakshakCard | null>(null);
  const [selectedStack, setSelectedStack] = useState<StackLayer | null>(null);
  const [showModes, setShowModes] = useState(false);
  const [motionPaused, setMotionPaused] = useState(false);
  const [saved, setSaved] = useState(false);
  const [fullFrame, setFullFrame] = useState(false);
  const [demoInput, setDemoInput] = useState(DEMO_SAMPLES[0].text);
  const demoResult = analyzeHinglishSample(demoInput);

  const root = useRef<HTMLDivElement>(null);
  const hero = useRef<HTMLElement>(null);
  const gallery = useRef<HTMLDivElement>(null);
  const library = useRef<HTMLElement>(null);
  const counter = useRef<HTMLSpanElement>(null);

  useGSAP(
    () => {
      const media = gsap.matchMedia();
      media.add(
        {
          reduce: "(prefers-reduced-motion: reduce)",
          wide: "(min-width: 760px)",
          tall: "(min-height: 650px)",
        },
        (context) => {
          const { reduce, wide, tall } = context.conditions!;
          const select = gsap.utils.selector(root);

          if (reduce) {
            if (counter.current) counter.current.textContent = "12";
            return;
          }

          const isDark = document.documentElement.dataset.theme === "dark";
          const counterValue = { value: 0 };
          const intro = gsap.timeline({ defaults: { ease: "power2.out" } });
          intro
            .fromTo(
              select(".daytake-hero-cta"),
              {
                opacity: 0.45,
                backgroundColor: isDark ? "#059669" : "#6ee7b7",
              },
              {
                opacity: 1,
                backgroundColor: isDark ? "#34d399" : "#059669",
                clearProps: "backgroundColor",
                duration: 1.15,
              },
              0
            )
            .to(
              counterValue,
              {
                value: 12,
                duration: 1.6,
                ease: "power2.out",
                onUpdate: () => {
                  if (counter.current) {
                    counter.current.textContent = String(Math.round(counterValue.value));
                  }
                },
              },
              0.1
            );

          // The matrix owns 3D orientation; each child track owns its opposing travel.
          const unfurl = gsap.timeline({
            defaults: { ease: "none" },
            scrollTrigger: {
              trigger: hero.current,
              start: "top top",
              end: wide && tall ? () => "+=" + Math.round(innerHeight * 0.7) : "bottom top",
              pin: !!(wide && tall),
              pinSpacing: true,
              scrub: 0.85,
              anticipatePin: 1,
              invalidateOnRefresh: true,
            },
          });
          unfurl
            .addLabel("unfurl", 0)
            .fromTo(
              select(".daytake-mosaic-grid"),
              { rotationX: 18, rotationY: -24, rotationZ: -12, z: -150 },
              { rotationX: 3, rotationY: -3, rotationZ: -5, z: 0, duration: 1 },
              "unfurl"
            );
          gsap.utils.toArray<HTMLElement>(".daytake-mosaic-track", root.current).forEach((track, index) => {
            unfurl.fromTo(
              track,
              { yPercent: index === 1 ? -24 : -3 },
              { yPercent: index === 1 ? -4 : -25, duration: 1 },
              "unfurl"
            );
          });

          const featureCards = select(".daytake-feature");
          const featureIcons = select(".daytake-feature-icon");
          gsap
            .timeline({
              defaults: { duration: 0.55, ease: "power3.out" },
              scrollTrigger: {
                trigger: select(".daytake-features")[0],
                start: "top 82%",
                once: true,
              },
            })
            .fromTo(featureCards, { opacity: 0.3, x: wide ? 28 : 12 }, { opacity: 1, x: 0, stagger: 0.13 }, 0)
            .fromTo(
              featureIcons,
              { scale: 0.55 },
              { scale: 1, stagger: 0.13, ease: "back.out(1.5)" },
              0.08
            );

          // Scroll entrance and the horizontal glide use different wrappers.
          const badges = gsap
            .timeline({ paused: true })
            .fromTo(
              select(".daytake-photo-badge"),
              { scale: 0, autoAlpha: 0 },
              { scale: 1, autoAlpha: 1, duration: 0.44, stagger: 0.018, ease: "back.out(1.45)" }
            );
          const arrival = gsap.timeline({
            defaults: { ease: "power2.out" },
            scrollTrigger: {
              trigger: library.current,
              start: "top 92%",
              end: "top 50%",
              scrub: 0.85,
              invalidateOnRefresh: true,
              onUpdate: (self) => {
                if (self.progress > 0.96) badges.play();
              },
            },
          });
          arrival.addLabel("photos", 0);
          gsap.utils.toArray<HTMLElement>(".daytake-gallery-group", root.current).forEach((group) => {
            arrival.fromTo(
              group.querySelectorAll(".daytake-photo-arrival"),
              { x: () => Math.min(innerWidth, 1300) * 0.83, autoAlpha: 0 },
              { x: 0, autoAlpha: 1, duration: 0.65, stagger: 0.09 },
              "photos"
            );
          });
          if (tall) {
            ScrollTrigger.create({
              trigger: library.current,
              start: "center center",
              end: () => "+=" + Math.round(innerHeight * (wide ? 0.66 : 0.38)),
              pin: true,
              pinSpacing: true,
              anticipatePin: 1,
              invalidateOnRefresh: true,
            });
          }

          const editorialTimeline = gsap.timeline({
            defaults: { ease: "power2.out" },
            scrollTrigger: {
              trigger: select(".daytake-editorial")[0],
              start: "top 88%",
              end: wide ? "center 43%" : "top 12%",
              scrub: 0.85,
              invalidateOnRefresh: true,
            },
          });
          editorialTimeline
            .addLabel("grow", 0)
            .fromTo(
              select(".daytake-editorial-media"),
              { scale: 0.65, yPercent: 12 },
              { scale: 1, yPercent: 0, duration: 0.75, ease: "none" },
              "grow"
            )
            .addLabel("assemble", 0.42)
            .fromTo(
              select(".daytake-editorial-toolbar"),
              { x: -65, autoAlpha: 0 },
              { x: 0, autoAlpha: 1, duration: 0.38 },
              "assemble"
            )
            .fromTo(
              select(".daytake-audio"),
              { y: 56, autoAlpha: 0 },
              { y: 0, autoAlpha: 1, duration: 0.4 },
              "assemble+=.1"
            )
            .fromTo(
              select(".daytake-editorial-question"),
              { x: 38, y: 26, scale: 0.7, autoAlpha: 0 },
              { x: 0, y: 0, scale: 1, autoAlpha: 1, duration: 0.43, ease: "back.out(1.1)" },
              "assemble+=.14"
            )
            .fromTo(
              select(".daytake-editorial-actions"),
              { x: 35, autoAlpha: 0 },
              { x: 0, autoAlpha: 1, duration: 0.35 },
              "assemble+=.15"
            )
            .fromTo(
              select(".daytake-trust-item"),
              { x: 20, autoAlpha: 0 },
              { x: 0, autoAlpha: 1, duration: 0.3, stagger: 0.07 },
              "assemble+=.3"
            )
            .fromTo(
              select(".daytake-editorial-connector"),
              { drawSVG: "0%" },
              { drawSVG: "100%", duration: 0.4, ease: "none" },
              "assemble+=.38"
            )
            .fromTo(
              select(".daytake-editorial-result"),
              { scale: 0.85, autoAlpha: 0 },
              { scale: 1, autoAlpha: 1, duration: 0.25 },
              "assemble+=.66"
            );

          // A single reversible sequence: tinted plates, inner layer emblems,
          // card blooms, then the outer pair. Nothing runs on an idle loop.
          const field = select(".daytake-portrait-field")[0] as HTMLElement;
          const peopleTimeline = gsap.timeline({
            defaults: { ease: "power2.out" },
            scrollTrigger: {
              trigger: select(".daytake-people")[0],
              start: "clamp(top 72%)",
              end: "clamp(bottom 92%)",
              scrub: 0.85,
              invalidateOnRefresh: true,
            },
          });
          peopleTimeline
            .fromTo(select(".daytake-portrait-line"), { y: 40 }, { y: 0, duration: 1.5 }, 0)
            .fromTo(
              select(".daytake-portrait-trace"),
              { drawSVG: "0%" },
              { drawSVG: "100%", duration: 1.65, ease: "none" },
              0.12
            );

          select(".daytake-creator-arrival").forEach((item: HTMLElement, index: number) => {
            const inner = index === 1 || index === 2;
            const side = index < 2 ? -1 : 1;
            const at = inner ? 0.22 + (index - 1) * 0.09 : 1.02 + (index === 3 ? 0.08 : 0);
            const plate = item.querySelector(".daytake-creator-backplate");
            const avatar = item.querySelector(".daytake-creator-avatar");
            const body = item.querySelector(".daytake-creator-body");
            const caption = item.querySelector(".daytake-creator-caption");
            const travel = field.clientWidth * (wide ? 0.34 : 0.23);

            if (inner) {
              peopleTimeline.fromTo(item, { y: 110, scale: 0.7 }, { y: 0, scale: 1, duration: 0.94 }, 0);
            } else {
              peopleTimeline.fromTo(
                item,
                { x: side * travel, y: 56, scale: 0.72 },
                {
                  motionPath: {
                    path: [
                      { x: side * travel, y: 56 },
                      { x: side * travel * 0.43, y: -28 },
                      { x: 0, y: 0 },
                    ],
                    curviness: 1.2,
                  },
                  scale: 1,
                  duration: 1.05,
                },
                0.48
              );
            }

            peopleTimeline
              .fromTo(
                plate,
                { opacity: 0, rotation: stackLayers[index].tilt + side * 16 },
                { opacity: 1, rotation: stackLayers[index].tilt, duration: 0.85 },
                inner ? 0 : 0.2
              )
              .fromTo(
                avatar,
                { scale: 0.1, autoAlpha: 0 },
                { scale: 1, autoAlpha: 1, duration: 0.46, ease: "power3.out" },
                at
              )
              .fromTo(
                body,
                { clipPath: "circle(2% at 50% 27%)", opacity: 0 },
                { clipPath: "circle(100% at 50% 45%)", opacity: 1, duration: 0.48 },
                at + 0.24
              )
              .fromTo(
                caption,
                { y: 8, autoAlpha: 0 },
                { y: 0, autoAlpha: 1, duration: 0.25 },
                at + 0.47
              );
          });

          select(".daytake-particle-arrival").forEach((dot: HTMLElement, index: number) => {
            const direction = index % 2 ? -1 : 1;
            const reach = wide ? 135 : 45;
            peopleTimeline.fromTo(
              dot,
              { x: direction * -reach, y: 62, autoAlpha: 0 },
              {
                autoAlpha: 1,
                duration: 1.9,
                ease: "none",
                motionPath: {
                  path: [
                    { x: direction * -reach, y: 62 },
                    { x: direction * -reach * 0.2, y: -48 - index * 7 },
                    { x: 0, y: 0 },
                  ],
                  curviness: 1.5,
                },
              },
              index * 0.035
            );
          });

          // Keyboard users can reach the stack buttons before a scrub finishes.
          // Reveal the composition immediately instead of focusing a hidden seed.
          const revealFocusedCreator = (event: FocusEvent) => {
            if ((event.target as HTMLElement).matches(".daytake-creator:focus-visible")) {
              peopleTimeline.scrollTrigger?.getTween()?.progress(1);
              peopleTimeline.progress(1);
            }
          };
          field.addEventListener("focusin", revealFocusedCreator);

          let disposed = false;
          const refresh = () => {
            if (!disposed) ScrollTrigger.refresh();
          };
          document.fonts.ready.then(refresh);

          return () => {
            disposed = true;
            field.removeEventListener("focusin", revealFocusedCreator);
          };
        }
      );
      return () => media.revert();
    },
    { scope: root }
  );

  useEffect(() => {
    const strip = gallery.current;
    if (!strip) return;
    const media = gsap.matchMedia();
    media.add("(prefers-reduced-motion: no-preference)", () => {
      const tracks = gsap.utils.toArray<HTMLDivElement>(".daytake-gallery-lane", strip).map((lane, index) => ({
        lane,
        group: lane.firstElementChild as HTMLElement,
        direction: index === 0 ? 1 : -1,
        period: 0,
        position: 0,
        rendered: 0,
        resumeAt: 0,
      }));
      const measure = () => {
        tracks.forEach((track) => {
          const period = track.group.offsetWidth;
          if (period === track.period) return;
          track.position = track.period
            ? (track.position / track.period) * period
            : track.direction === 1
              ? 0
              : period;
          track.period = period;
          track.lane.scrollLeft = track.position;
          track.rendered = track.lane.scrollLeft;
        });
      };
      const tick = (time: number, elapsed: number) => {
        if (document.hidden || root.current?.dataset.motionPaused === "true") return;
        const inspecting = !!strip.querySelector(":focus-visible") || strip.matches(":active");
        for (const track of tracks) {
          if (track.lane.scrollLeft !== track.rendered) {
            track.position = track.lane.scrollLeft;
            track.rendered = track.lane.scrollLeft;
            track.resumeAt = time + 0.8;
          }
          if (time < track.resumeAt || inspecting || !track.period) continue;
          track.position = gsap.utils.wrap(
            0,
            track.period,
            track.position + track.direction * Math.min(elapsed, 48) * 0.032
          );
          track.lane.scrollLeft = track.position;
          track.rendered = track.lane.scrollLeft;
        }
      };
      measure();
      const resize = new ResizeObserver(measure);
      tracks.forEach((track) => resize.observe(track.group));
      const view = new IntersectionObserver(([entry]) => {
        gsap.ticker.remove(tick);
        if (entry.isIntersecting) gsap.ticker.add(tick);
      });
      view.observe(strip);
      return () => {
        resize.disconnect();
        view.disconnect();
        gsap.ticker.remove(tick);
      };
    });
    return () => media.revert();
  }, []);

  const motionControl = (
    <button
      className="daytake-motion-toggle"
      type="button"
      aria-label={motionPaused ? "Resume screen gallery motion" : "Pause screen gallery motion"}
      aria-pressed={motionPaused}
      onClick={() => setMotionPaused((value) => !value)}
    >
      {motionPaused ? <Play aria-hidden="true" /> : <Pause aria-hidden="true" />}
      <span>{motionPaused ? "Resume" : "Pause"}</span>
    </button>
  );

  function screenCard(card: CallRakshakCard, copy = false) {
    const Icon = categoryIcons[card.category];
    return (
      <div className="daytake-photo-arrival" key={card.id}>
        <button
          className="daytake-photo"
          type="button"
          tabIndex={copy ? -1 : undefined}
          onMouseDown={copy ? (event) => event.preventDefault() : undefined}
          aria-label={"Preview " + card.title}
          onClick={() => setSelected(card)}
        >
          <img
            src={card.src}
            alt={copy ? "" : card.description}
            width={card.width}
            height={card.height}
            loading="lazy"
            decoding="async"
          />
          <span className="daytake-photo-badge daytake-category-badge">
            <Icon aria-hidden="true" />
          </span>
          <span className="daytake-photo-badge daytake-play-badge">
            <ArrowUpRight aria-hidden="true" />
          </span>
          <span className="daytake-photo-caption">{card.title}</span>
        </button>
      </div>
    );
  }

  return (
    <div
      className="daytake"
      ref={root}
      id="top"
      data-motion-paused={motionPaused || !!selected || !!selectedStack || showModes}
    >
      <a className="preview-skip" href="#library">
        Skip to screens
      </a>
      <header className="daytake-header daytake-wrap">
        <a className="daytake-logo" href="#top">
          <ShieldCheck aria-hidden="true" />
          CallRakshak
        </a>
        <nav aria-label="Main navigation">
          <a href="#about">Modes</a>
          <a href="#library">Screens</a>
          <a href="#portraits">Stack</a>
          <a href="#try-engine">Try AI</a>
        </nav>
        <div className="daytake-header-actions">
          <a
            className="daytake-header-github"
            href={REPO_URL}
            target="_blank"
            rel="noopener noreferrer"
            aria-label="View CallRakshak on GitHub"
          >
            <GithubIcon />
            <span>GitHub</span>
          </a>
          <ThemeToggle {...theme} />
        </div>
      </header>
      <main>
        <section className="daytake-hero" ref={hero} aria-labelledby="daytake-title">
          <div className="daytake-mosaic" aria-hidden="true">
            <div className="daytake-mosaic-grid">
              {mosaic.map((column, index) => (
                <div className="daytake-mosaic-column" key={index}>
                  <div className="daytake-mosaic-track">
                    {[0, 1].map((copy) => (
                      <div className="daytake-mosaic-set" key={copy}>
                        {column.map((card) => (
                          <img
                            key={card.id}
                            src={card.src}
                            alt=""
                            width="358"
                            height="358"
                            className="daytake-mosaic-tile"
                            decoding="async"
                            fetchPriority={index === 1 && copy === 0 ? "high" : "auto"}
                          />
                        ))}
                      </div>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </div>
          <div className="daytake-wrap daytake-hero-content">
            <h1 id="daytake-title">
              Familiar dialer.
              <br />
              <span>Honest safety.</span>
            </h1>
            <p>
              A genuine Android default Phone app with on-device VoIP scam detection and zero cloud
              snooping.
            </p>
            <a
              href={DOWNLOAD_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="daytake-primary daytake-hero-cta"
            >
              Download Now <Download aria-hidden="true" />
            </a>
            <div className="daytake-counter">
              <span className="daytake-counter-icon">
                <ShieldAlert aria-hidden="true" />
              </span>
              <span>
                <small>Scam risk categories</small>
                <strong aria-label="12 Hindi, English and Hinglish">
                  <span className="daytake-counter-value" ref={counter} aria-hidden="true">
                    12
                  </span>
                  <span className="daytake-counter-note">(Hindi, English &amp; Hinglish)</span>
                </strong>
              </span>
            </div>
          </div>
          <div className="daytake-hero-foot daytake-wrap">
            <span>Built for Android · Open architecture</span>
            <a href="#about">
              See how it works <ArrowDown aria-hidden="true" />
            </a>
          </div>
        </section>

        <section className="daytake-features daytake-wrap" id="about" aria-label="CallRakshak calling modes and safety">
          <div className="daytake-feature-grid">
            {features.map(({ title, description, icon: Icon }) => (
              <article className="daytake-feature" key={title}>
                <span className="daytake-feature-icon">
                  <Icon aria-hidden="true" />
                </span>
                <h2>{title}</h2>
                <p>{description}</p>
              </article>
            ))}
          </div>
        </section>

        <section className="daytake-library" id="library" ref={library} aria-labelledby="library-title">
          <div className="daytake-library-heading daytake-wrap">
            <h2 id="library-title">
              Five destinations. <span>One clear system.</span>
            </h2>
            <p>Home, Calls, Contacts, Messages, and Protection—built with Material 3 and Jetpack Compose.</p>
          </div>
          <div className="daytake-gallery" ref={gallery}>
            <div className="daytake-gallery-tilt">
              {galleryRows.map((row, index) => (
                <div
                  className="daytake-gallery-lane"
                  key={index}
                  aria-label={index === 0 ? "First CallRakshak screens row" : "Second CallRakshak screens row"}
                >
                  {[0, 1, 2].map((copy) => (
                    <div
                      key={copy}
                      className={"daytake-gallery-group" + (copy ? " daytake-gallery-copy" : "")}
                      aria-hidden={copy ? "true" : undefined}
                    >
                      {row.map((card) => screenCard(card, !!copy))}
                    </div>
                  ))}
                </div>
              ))}
            </div>
          </div>
          <div className="daytake-gallery-footer daytake-wrap">
            <span>Tap any screen to inspect architecture &amp; mode boundaries.</span>
            {motionControl}
          </div>
        </section>

        <section className="daytake-editorial daytake-wrap" aria-labelledby="daytake-editorial-title">
          <figure className="daytake-editorial-figure">
            <div className="daytake-editorial-stage">
              <div className="daytake-editorial-media">
                <button
                  className="daytake-editorial-photo"
                  type="button"
                  data-full-frame={fullFrame}
                  aria-label={"Open featured architecture card " + editorial.title}
                  onClick={() => setSelected(editorial)}
                >
                  <img
                    src={editorial.src}
                    alt={editorial.description}
                    width={editorial.width}
                    height={editorial.height}
                    loading="lazy"
                  />
                </button>
                <button
                  className="daytake-editorial-open"
                  type="button"
                  aria-label="Compare Cellular and VoIP calling modes"
                  onClick={() => setShowModes(true)}
                >
                  <GitCompareArrows aria-hidden="true" />
                </button>
              </div>
              <div className="daytake-editorial-toolbar" role="group" aria-label="Architecture card tools">
                <button aria-label="Open full view" onClick={() => setSelected(editorial)}>
                  <ImageIcon aria-hidden="true" />
                </button>
                <button
                  aria-label="Toggle full-frame fit"
                  aria-pressed={fullFrame}
                  onClick={() => setFullFrame((value) => !value)}
                >
                  <Crop aria-hidden="true" />
                </button>
                <button
                  aria-label={saved ? "Verified local-first architecture" : "Mark architecture verified"}
                  aria-pressed={saved}
                  onClick={() => setSaved((value) => !value)}
                >
                  {saved ? <Check aria-hidden="true" /> : <ShieldCheck aria-hidden="true" />}
                </button>
                <a
                  href={REPO_URL}
                  target="_blank"
                  rel="noopener noreferrer"
                  aria-label="View CallRakshak repository on GitHub"
                >
                  <ArrowUpRight aria-hidden="true" />
                </a>
              </div>
              <div
                className="daytake-audio"
                aria-label="On-device Silero VAD audio pipeline, 16 kHz PCM, 0 bytes saved"
              >
                <div className="daytake-waveform" aria-hidden="true">
                  {waveform.map((height, index) => (
                    <i key={index} style={{ height }} />
                  ))}
                </div>
                <div className="daytake-audio-meta">
                  <span>
                    <AudioLines size={11} aria-hidden="true" /> On-device VAD · 16 kHz PCM
                  </span>
                  <span>0 B saved</span>
                </div>
                <span className="daytake-audio-progress" aria-hidden="true" />
              </div>
              <svg
                className="daytake-editorial-line"
                viewBox="0 0 100 100"
                preserveAspectRatio="none"
                aria-hidden="true"
              >
                <path
                  className="daytake-editorial-connector"
                  d="M 86 61 H 94 Q 97 61 97 64 V 85 Q 97 88 94 88 H 79 M 82 86 L 79 88 L 82 90"
                />
              </svg>
              <button
                className="daytake-editorial-card daytake-editorial-question"
                type="button"
                aria-label="Preview Caller Stream Hinglish and negation check"
                onClick={() => setSelected(question)}
              >
                <span className="daytake-mini-image">
                  <img src={question.src} alt="" width="358" height="358" loading="lazy" />
                  <i>
                    <Cpu aria-hidden="true" />
                  </i>
                </span>
                <strong>Caller Stream</strong>
                <small>Hinglish &amp; negation check</small>
              </button>
              <button
                className="daytake-editorial-card daytake-editorial-result"
                type="button"
                aria-label="Preview Live Warning card"
                onClick={() => setSelected(result)}
              >
                <img src={result.src} alt="" width="358" height="358" loading="lazy" />
                <strong>Live Warning</strong>
                <small>Clear risk reason</small>
              </button>
            </div>
            <figcaption>LiveKit VoIP protection. Separate streams, local inference.</figcaption>
          </figure>
          <div className="daytake-editorial-content">
            <h2 id="daytake-editorial-title">
              On-device intelligence.
              <br />
              <span>Zero cloud audio.</span>
            </h2>
            <p>
              CallRakshak keeps cellular Telecom calling honest and separates it from LiveKit VoIP
              protection. Speech recognition and scam scoring run locally on your Android device—no
              cloud ASR, no cloud LLM, and no permanent audio storage.
            </p>
            <div className="daytake-editorial-actions">
              <a
                className="daytake-primary"
                href={REPO_URL}
                target="_blank"
                rel="noopener noreferrer"
              >
                View on GitHub <ArrowUpRight aria-hidden="true" />
              </a>
              <button
                className="daytake-watch"
                type="button"
                onClick={() => setShowModes(true)}
              >
                <span>
                  <GitCompareArrows aria-hidden="true" />
                </span>
                Calling modes explained
              </button>
            </div>
            <div className="daytake-trust">
              <div className="daytake-trust-item">
                <Cpu aria-hidden="true" />
                <span>
                  <strong>On-device AI</strong>
                  No cloud ASR/LLM
                </span>
              </div>
              <div className="daytake-trust-item">
                <ShieldCheck aria-hidden="true" />
                <span>
                  <strong>Zero audio saved</strong>
                  Bounded RAM buffers
                </span>
              </div>
              <div className="daytake-trust-item">
                <Scale aria-hidden="true" />
                <span>
                  <strong>Honest boundaries</strong>
                  Cellular ≠ VoIP capture
                </span>
              </div>
            </div>
          </div>
        </section>

        <section className="daytake-people" id="portraits" aria-labelledby="daytake-people-title">
          <div className="daytake-wrap">
            <h2 id="daytake-people-title">
              Under the hood
              <br />
              <span>by design.</span>
            </h2>
            <p>Native Android reliability paired with local speech intelligence.</p>
          </div>
          <div className="daytake-portrait-field">
            {waves.map(({ layout, box, path }) => (
              <svg
                key={layout}
                className={"daytake-portrait-line daytake-portrait-line-" + layout}
                viewBox={box}
                preserveAspectRatio="none"
                aria-hidden="true"
              >
                <path className="daytake-portrait-trace" d={path} />
              </svg>
            ))}
            {[0, 1, 2, 3].map((index) => (
              <span
                className={"daytake-particle-arrival particle-" + index}
                key={index}
                aria-hidden="true"
              >
                <i className="daytake-particle" />
              </span>
            ))}
            <ul className="daytake-creators">
              {stackLayers.map((layer) => (
                <li className="daytake-creator-arrival" key={layer.id}>
                  <button
                    className="daytake-creator"
                    type="button"
                    onClick={() => setSelectedStack(layer)}
                    aria-label={"Inspect " + layer.name + " technical details"}
                  >
                    <span
                      className={"daytake-creator-plate " + layer.color}
                      style={{ "--tilt": layer.tilt + "deg" } as CSSProperties}
                    >
                      <span
                        className={"daytake-creator-backplate " + layer.color}
                        aria-hidden="true"
                      />
                      <span className="daytake-creator-body" aria-hidden="true" />
                      <span className="daytake-creator-avatar">
                        <img
                          src={layer.avatarSrc}
                          alt=""
                          width="120"
                          height="120"
                          loading="lazy"
                        />
                      </span>
                      <span className="daytake-creator-caption">
                        <strong>{layer.name}</strong>
                        <span className="daytake-creator-badge">
                          {layer.badge} <ArrowUpRight aria-hidden="true" />
                        </span>
                      </span>
                    </span>
                    <small className="daytake-creator-specialty">{layer.specialty}</small>
                  </button>
                </li>
              ))}
            </ul>
          </div>
          <a
            className="daytake-text-link"
            href={REPO_URL}
            target="_blank"
            rel="noopener noreferrer"
          >
            Inspect the Kotlin codebase on GitHub <ArrowUpRight aria-hidden="true" />
          </a>
        </section>

        <section className="daytake-sandbox daytake-wrap" id="try-engine" aria-labelledby="try-engine-title">
          <div className="daytake-sandbox-head">
            <h2 id="try-engine-title">
              Test the 12-category <span>Hinglish engine.</span>
            </h2>
            <p>
              Browser preview of CallRakshak&apos;s speaker-aware, negation-safe local scorer—no text leaves this page.
            </p>
          </div>
          <div className="daytake-sandbox-card">
            <div className="daytake-sandbox-chips" role="group" aria-label="Sample scam and safe phrases">
              {DEMO_SAMPLES.map((sample) => (
                <button
                  key={sample.id}
                  type="button"
                  className={"daytake-sandbox-chip" + (demoInput === sample.text ? " is-active" : "")}
                  onClick={() => setDemoInput(sample.text)}
                >
                  {sample.label}
                </button>
              ))}
            </div>
            <label className="preview-visually-hidden" htmlFor="callrakshak-demo-input">
              Caller phrase in Hindi, English, or Hinglish
            </label>
            <textarea
              id="callrakshak-demo-input"
              className="daytake-sandbox-input"
              rows={3}
              value={demoInput}
              onChange={(event) => setDemoInput(event.target.value)}
              placeholder="Type a caller phrase in Hindi, English, or Hinglish (e.g., 'Please share your OTP for KYC')..."
            />
            <div className={"daytake-sandbox-result is-" + demoResult.level.toLowerCase()} aria-live="polite">
              <div className="daytake-sandbox-result-top">
                <span className="daytake-sandbox-badge">{demoResult.level} RISK</span>
                <strong>{demoResult.headline}</strong>
              </div>
              <p>{demoResult.reason}</p>
              <p className="daytake-sandbox-reply">
                <strong>Safe reply:</strong> &ldquo;{demoResult.safeResponse}&rdquo;
              </p>
              {demoResult.indicators.length > 0 && (
                <div className="daytake-sandbox-tags">
                  {demoResult.indicators.map((tag) => (
                    <span key={tag}>{tag}</span>
                  ))}
                </div>
              )}
            </div>
          </div>
        </section>
      </main>
      <footer className="daytake-footer daytake-wrap">
        <div>
          <a className="daytake-logo" href="#top">
            <ShieldCheck aria-hidden="true" />
            CallRakshak
          </a>
          <p>Familiar phone UX. On-device intelligence. Honest privacy.</p>
        </div>
        <nav aria-label="Footer navigation">
          <a href="#about">Modes</a>
          <a href="#library">Screens</a>
          <a href="#portraits">Stack</a>
          <a href="#try-engine">Try AI</a>
          <a href={REPO_URL} target="_blank" rel="noopener noreferrer">
            GitHub
          </a>
        </nav>
        <small className="daytake-demo-note">
          CallRakshak is an Android communication and safety project built with Kotlin and Jetpack
          Compose. Default dialer mode manages standard cellular calls via Android Telecom and does
          not claim two-way cellular audio recording or live cellular AI transcription. Real-time
          on-device VoIP scam warnings apply to CallRakshak LiveKit VoIP calls.
        </small>
        <div className="daytake-release-strip" aria-label="Android APK Release Details">
          <div className="daytake-release-specs">
            <span className="daytake-release-badge">v1.0.0 APK</span>
            <span className="daytake-release-dot" aria-hidden="true">·</span>
            <span>324.66 MB (bundled Whisper Tiny INT8)</span>
            <span className="daytake-release-dot" aria-hidden="true">·</span>
            <span>Android 8.0–16</span>
          </div>
          <div className="daytake-release-links">
            <a
              href={RELEASES_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="daytake-release-link"
            >
              Release notes &amp; install guide <ArrowUpRight aria-hidden="true" />
            </a>
            <a
              href={DOWNLOAD_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="daytake-release-download"
            >
              <Download aria-hidden="true" /> Download APK
            </a>
          </div>
        </div>
      </footer>

      {selected && (
        <PreviewDialog label={selected.title} onClose={() => setSelected(null)}>
          <img
            className="daytake-dialog-photo"
            src={selected.src}
            alt={selected.description}
            width={selected.width}
            height={selected.height}
          />
          <div className="daytake-dialog-info">
            <div>
              <span className="daytake-dialog-tag">
                {selected.category === "Dialer" && <Phone aria-hidden="true" />}
                {selected.category === "VoIP AI" && <Cpu aria-hidden="true" />}
                {selected.category === "Safety" && <ShieldCheck aria-hidden="true" />}
                {selected.category}
              </span>
              <h2>{selected.title}</h2>
              <p>{selected.description}</p>
            </div>
            <a
              className="daytake-dialog-cta"
              href={REPO_URL}
              target="_blank"
              rel="noopener noreferrer"
            >
              View Repository <ArrowUpRight aria-hidden="true" />
            </a>
          </div>
        </PreviewDialog>
      )}

      {selectedStack && (
        <PreviewDialog label={selectedStack.name} onClose={() => setSelectedStack(null)}>
          <img
            className="daytake-dialog-photo"
            src={selectedStack.card.src}
            alt={selectedStack.card.description}
            width={selectedStack.card.width}
            height={selectedStack.card.height}
          />
          <div className="daytake-dialog-info">
            <div>
              <span className="daytake-dialog-tag">{selectedStack.badge}</span>
              <h2>
                {selectedStack.name} · {selectedStack.specialty}
              </h2>
              <ul className="daytake-stack-modal-list">
                {selectedStack.highlights.map((item) => (
                  <li key={item}>{item}</li>
                ))}
              </ul>
            </div>
            <a
              className="daytake-dialog-cta"
              href={REPO_URL}
              target="_blank"
              rel="noopener noreferrer"
            >
              View Repository <ArrowUpRight aria-hidden="true" />
            </a>
          </div>
        </PreviewDialog>
      )}

      {showModes && (
        <PreviewDialog label="Calling modes explained" onClose={() => setShowModes(false)}>
          <div className="daytake-modes-modal">
            <div className="daytake-modes-header">
              <h2>Calling modes explained</h2>
              <p>
                CallRakshak separates standard carrier calling from protected VoIP calling so
                capabilities stay transparent and verifiable on Android.
              </p>
            </div>
            <div className="daytake-modes-grid">
              <section className="daytake-mode-panel" aria-label="Cellular Mode">
                <span className="daytake-mode-pill">
                  <Phone size={12} aria-hidden="true" /> Cellular Mode
                </span>
                <h3>Android Telecom Default Dialer</h3>
                <ul className="daytake-mode-list">
                  <li>
                    Registered as default Phone &amp; Caller ID app via <code>RoleManager.ROLE_DIALER</code>{" "}
                    and <code>ROLE_CALL_SCREENING</code>.
                  </li>
                  <li>
                    Screens incoming numbers locally using Room reports, STIR/SHAKEN status, Restricted ID,
                    and <code>140xx</code>/<code>1600xx</code> checks.
                  </li>
                  <li>
                    Includes Mid-Call <strong>&ldquo;Check What Caller Asked&rdquo;</strong> assist (1-tap{" "}
                    <em>End Call &amp; Flag Spam</em>) plus offline Share-to-Scan for SMS and URLs.
                  </li>
                </ul>
                <div className="daytake-mode-boundary">
                  <strong>Platform boundary:</strong> Android blocks <code>CAPTURE_AUDIO_OUTPUT</code> for
                  ordinary apps—standard SIM mode never captures raw two-way carrier audio.
                </div>
              </section>

              <section className="daytake-mode-panel is-voip" aria-label="CallRakshak VoIP Mode">
                <span className="daytake-mode-pill">
                  <ShieldCheck size={12} aria-hidden="true" /> CallRakshak VoIP &amp; Mic AI
                </span>
                <h3>LiveKit + On-Device Speech Safety</h3>
                <ul className="daytake-mode-list">
                  <li>
                    LiveKit decodes Float32 &amp; split-band audio into isolated local (<code>USER</code>) and
                    remote (<code>CALLER</code>) 16 kHz mono PCM streams.
                  </li>
                  <li>
                    Offline <code>sherpa-onnx</code> pipeline (<code>Whisper Tiny INT8</code> +{" "}
                    <code>Silero VAD</code>) scores 12 Hindi, English, and Hinglish risk categories and fires
                    heads-up notifications.
                  </li>
                  <li>
                    Includes a single-phone <strong>Live Mic AI Check</strong> inside Demo Mode for quick
                    offline voice verification (separate from cellular SIM calls).
                  </li>
                </ul>
                <div className="daytake-mode-boundary">
                  <strong>Privacy &amp; RAM guarantee:</strong> Bounded volatile RAM buffers—zero permanent
                  audio/transcript storage and zero cloud ASR or LLM uploads.
                </div>
              </section>
            </div>
            <div className="daytake-modes-foot">
              <span>Built with Kotlin &amp; Jetpack Compose · No cloud snooping</span>
              <a
                className="daytake-dialog-cta"
                href={REPO_URL}
                target="_blank"
                rel="noopener noreferrer"
              >
                Inspect on GitHub <ArrowUpRight aria-hidden="true" />
              </a>
            </div>
          </div>
        </PreviewDialog>
      )}
    </div>
  );
}
