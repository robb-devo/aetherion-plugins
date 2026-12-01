import { interpolate, SITE_VARS } from '../../copy.js'
import { useLang } from '../../i18n.jsx'
import { HERO, shotSet, shotSrc } from '../../shots.js'
import { JoinLinks, ServerRow } from './Server.jsx'

/** The first screen: a real morning in the game, the name over it, and the row you already know from your server list. */
export default function Hero() {
  const { copy, lang } = useLang()
  const t = copy.home.hero
  return (
    <section id="hero" className="hero">
      <div className="hero-pic" aria-hidden="true">
        <img src={shotSrc(HERO.name, 1600)} srcSet={shotSet(HERO.name, HERO.widths)} sizes="100vw" width="1920" height="1080" alt="" fetchPriority="high" decoding="async" draggable="false" />
      </div>
      <h1 className="hero-title">Lullvane</h1>
      <div className="hero-foot">
        <p className="hero-pitch">{t.pitch}</p>
        <ServerRow className="hero-row" />
        <JoinLinks className="hero-links" />
        <p className="hero-note">{interpolate(t.versionLine, SITE_VARS)}</p>
      </div>
      <p className="hero-cap">
        {copy.home.journey.shot} · {HERO.place[lang] ?? HERO.place.en}
      </p>
      <a href="#about" className="hero-scroll">
        {t.scroll}
        <svg viewBox="0 0 16 16" aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="square">
          <path d="M2.5 5.5L8 11l5.5-5.5" />
        </svg>
      </a>
    </section>
  )
}
