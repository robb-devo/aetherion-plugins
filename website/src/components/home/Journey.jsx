import { useCallback, useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { interpolate } from '../../copy.js'
import { useLang } from '../../i18n.jsx'
import { asset } from '../../lib/asset.js'
import { Link } from '../../router.jsx'
import { shotSet, shotSrc, STARTERS, starterSrc, STOPS } from '../../shots.js'

/**
 * The way a new player goes, one stop at a time. Each stop is a postcard: a real screenshot with more of
 * the same place behind it (the gallery), a few lines, and at most one small thing from the game's own
 * interface. Nothing moves on its own; a stop fades in once as it comes into view.
 */
const ORDER = ['lobby', 'morningbell', 'mainland', 'isles', 'pets', 'island']
const MORE = {
  morningbell: '/wiki/faq#first-steps',
  mainland: '/wiki/island',
  isles: '/wiki/skills',
  pets: '/wiki/pets',
  island: '/wiki/world#your-island',
}
const TRADES = [
  ['forage', 'foraging_axe_5'],
  ['farm', 'farming_hoe_5'],
  ['fish', 'fishing_rod_5'],
  ['mine', 'mining_pickaxe_5'],
  ['combat', 'combat_sword_5'],
]

const caption = (shot, lang) => (lang === 'de' ? shot[2] : shot[1])

/** One screenshot at the size the layout gives it. */
export function Shot({ name, sizes, alt = '', eager = false, className = '', widths }) {
  return (
    <img
      className={className}
      src={shotSrc(name, 960)}
      srcSet={shotSet(name, widths)}
      sizes={sizes}
      width="1600"
      height="900"
      alt={alt}
      loading={eager ? 'eager' : 'lazy'}
      decoding="async"
      draggable="false"
    />
  )
}

function Postcard({ id, place, onOpen }) {
  const { copy, lang } = useLang()
  const j = copy.home.journey
  const shots = STOPS[id]
  const thumbs = shots.slice(1, 4)
  const hidden = shots.length - 1 - thumbs.length
  return (
    <figure className="card">
      <button type="button" className="card-photo" onClick={() => onOpen(id, 0)} aria-label={`${j.more}: ${place}`}>
        <Shot name={shots[0][0]} sizes="(min-width: 1240px) 44rem, (min-width: 960px) 56vw, calc(100vw - 2rem)" alt={caption(shots[0], lang)} />
        {shots.length > 1 ? (
          <span className="card-count" aria-hidden="true">
            <GalleryIcon />
            {interpolate(j.photos, { n: shots.length })}
          </span>
        ) : null}
      </button>
      <figcaption className="card-cap">{caption(shots[0], lang)}</figcaption>
      {thumbs.length ? (
        <ul className="card-thumbs">
          {thumbs.map((shot, i) => (
            <li key={shot[0]}>
              <button type="button" onClick={() => onOpen(id, i + 1)} aria-label={`${caption(shot, lang)} (${place})`}>
                <Shot name={shot[0]} sizes="(min-width: 960px) 14rem, 30vw" widths={[480, 960]} />
                {hidden > 0 && i === thumbs.length - 1 ? <span className="card-thumb-more">+{hidden}</span> : null}
              </button>
            </li>
          ))}
        </ul>
      ) : null}
    </figure>
  )
}

function Starters({ note }) {
  const { lang } = useLang()
  return (
    <figure className="starters">
      <ul>
        {STARTERS.map((s) => (
          <li key={s.id} className="starter">
            <img src={starterSrc(s.id)} alt="" width="640" height="460" loading="lazy" decoding="async" draggable="false" />
            <p className="starter-name">{s.name}</p>
            <p className="starter-note">{s[lang] ?? s.en}</p>
          </li>
        ))}
      </ul>
      <figcaption className="card-cap">{note}</figcaption>
    </figure>
  )
}

function Extra({ id }) {
  const { copy } = useLang()
  const t = copy.home.journey.stops[id]
  if (id === 'mainland') {
    return (
      <Link to="/wiki/island" className="plate" aria-label={t.chart}>
        <img src={asset('world/chart-1000.webp')} alt="" width="1000" height="1000" loading="lazy" decoding="async" draggable="false" />
        <span className="plate-cap">{t.chart}</span>
      </Link>
    )
  }
  if (id === 'isles') {
    return (
      <div className="trades">
        <ul className="hotbar" aria-hidden="true">
          {TRADES.map(([trade, icon]) => (
            <li key={trade} className="hotbar-slot">
              <img src={asset(`items/${icon}.png`)} alt="" width="32" height="32" draggable="false" />
            </li>
          ))}
        </ul>
        <p className="trades-names">{TRADES.map(([trade]) => copy.game.trades[trade].name).join(', ')}</p>
      </div>
    )
  }
  return null
}

const SPHERES = ['catch_sphere_common', 'catch_sphere_rare', 'catch_sphere_epic', 'catch_sphere_legendary']

/** Pets: no photo, but three entries of the in-game Aetherlex, as their tooltips look, and the spheres that catch them. */
function Aetherlex({ cards }) {
  const { copy } = useLang()
  return (
    <figure className="lex">
      <ul className="hotbar lex-spheres" aria-hidden="true">
        {SPHERES.map((icon) => (
          <li key={icon} className="hotbar-slot">
            <img src={asset(`items/${icon}.png`)} alt="" width="32" height="32" draggable="false" />
          </li>
        ))}
      </ul>
      <ul className="lex-tips">
        {cards.map((card) => (
          <li key={card.name} className={`tip tip-${card.rarity}`}>
            <p className={`tip-name r-${card.rarity}`}>{card.name}</p>
            <p className="tip-note">{card.note}</p>
            <p className={`tip-rarity r-${card.rarity}`}>{copy.rarity[card.rarity]}</p>
          </li>
        ))}
      </ul>
    </figure>
  )
}

function Stop({ id, n, onOpen }) {
  const { copy } = useLang()
  const t = copy.home.journey.stops[id]
  return (
    <li id={`stop-${id}`} className="stop reveal">
      <header className="stop-head">
        <p className="stop-place">
          <span className="stop-pin" aria-hidden="true">
            {n}
          </span>
          {t.place}
        </p>
        <h3 className="stop-title">{t.title}</h3>
      </header>
      <div className="stop-pics">{STOPS[id] ? <Postcard id={id} place={t.place} onOpen={onOpen} /> : t.cards ? <Aetherlex cards={t.cards} /> : <Starters note={t.note} />}</div>
      <div className="stop-text">
        <p className="stop-body">{t.body}</p>
        <Extra id={id} />
        {t.more && MORE[id] ? (
          <p className="stop-more">
            <Link to={MORE[id]}>{t.more}</Link>
          </p>
        ) : null}
      </div>
    </li>
  )
}

function GalleryIcon() {
  return (
    <svg viewBox="0 0 16 16" className="h-4 w-4" aria-hidden="true" fill="currentColor" fillRule="evenodd" shapeRendering="crispEdges">
      <path d="M4 2h11v9H4zm1 1v5l3-3 2 2 2-2 2 2V3zM1 5h2v8h10v2H1z" />
    </svg>
  )
}

/** The gallery: one place, picture by picture. Arrow keys, swipe, Escape; the page stays where it was. */
function Lightbox({ id, index, onClose, onStep }) {
  const { copy, lang } = useLang()
  const j = copy.home.journey
  const shots = STOPS[id]
  const shot = shots[index]
  const ref = useRef(null)
  const swipe = useRef(null)

  useEffect(() => {
    const before = document.activeElement
    ref.current?.querySelector('.lb-close')?.focus()
    const root = document.documentElement
    const overflow = root.style.overflow
    root.style.overflow = 'hidden'
    return () => {
      root.style.overflow = overflow
      before?.focus?.({ preventScroll: true })
    }
  }, [])

  useEffect(() => {
    const onKey = (e) => {
      if (e.key === 'Escape') onClose()
      else if (e.key === 'ArrowRight') onStep(1)
      else if (e.key === 'ArrowLeft') onStep(-1)
      else if (e.key === 'Tab') {
        const items = [...(ref.current?.querySelectorAll('button') ?? [])]
        if (!items.length) return
        const at = items.indexOf(document.activeElement)
        const next = e.shiftKey ? (at <= 0 ? items.length - 1 : at - 1) : at === items.length - 1 ? 0 : at + 1
        items[next].focus()
        e.preventDefault()
      }
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [onClose, onStep])

  // the neighbours load while you look at this one
  useEffect(() => {
    for (const d of [1, -1]) {
      const near = shots[(index + d + shots.length) % shots.length]
      const img = new Image()
      img.src = shotSrc(near[0], 1600)
    }
  }, [index, shots])

  return (
    <div
      ref={ref}
      className="lb"
      role="dialog"
      aria-modal="true"
      aria-label={copy.home.journey.stops[id].place}
      onClick={(e) => {
        if (e.target === e.currentTarget || e.target.classList.contains('lb-fig')) onClose()
      }}
      onPointerDown={(e) => {
        swipe.current = { x: e.clientX, y: e.clientY }
      }}
      onPointerUp={(e) => {
        const s = swipe.current
        swipe.current = null
        if (!s) return
        const dx = e.clientX - s.x
        if (Math.abs(dx) > 50 && Math.abs(dx) > Math.abs(e.clientY - s.y)) onStep(dx < 0 ? 1 : -1)
      }}
    >
      <figure className="lb-fig">
        <img key={shot[0]} className="lb-img" src={shotSrc(shot[0], 1600)} srcSet={shotSet(shot[0], [960, 1600])} sizes="100vw" alt={caption(shot, lang)} draggable="false" />
        <figcaption className="lb-cap">
          <span>
            <span className="lb-place">{copy.home.journey.stops[id].place}</span> · {caption(shot, lang)}
          </span>
          <span className="lb-n">
            {index + 1} / {shots.length}
          </span>
        </figcaption>
      </figure>
      {shots.length > 1 ? (
        <>
          <button type="button" className="lb-btn lb-prev" onClick={() => onStep(-1)} aria-label={j.prev}>
            <Arrow dir="left" />
          </button>
          <button type="button" className="lb-btn lb-next" onClick={() => onStep(1)} aria-label={j.next}>
            <Arrow dir="right" />
          </button>
        </>
      ) : null}
      <button type="button" className="lb-btn lb-close" onClick={onClose} aria-label={j.close}>
        <svg viewBox="0 0 16 16" aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="square">
          <path d="M3.5 3.5l9 9M12.5 3.5l-9 9" />
        </svg>
      </button>
    </div>
  )
}

function Arrow({ dir }) {
  return (
    <svg viewBox="0 0 16 16" aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="square">
      <path d={dir === 'left' ? 'M10.5 2.5L5 8l5.5 5.5' : 'M5.5 2.5L11 8l-5.5 5.5'} />
    </svg>
  )
}

export default function Journey() {
  const { copy } = useLang()
  const j = copy.home.journey
  const [open, setOpen] = useState(null)
  const onOpen = useCallback((id, index) => setOpen({ id, index }), [])
  const onClose = useCallback(() => setOpen(null), [])
  const onStep = useCallback(
    (d) =>
      setOpen((o) => {
        if (!o) return o
        const n = STOPS[o.id].length
        return { id: o.id, index: (o.index + d + n) % n }
      }),
    [],
  )

  return (
    <section id="journey" className="journey" aria-labelledby="journey-title">
      <div className="journey-head reveal">
        <h2 id="journey-title" className="section-title">
          {j.title}
        </h2>
        <p className="section-lead">{j.lead}</p>
      </div>
      <ol className="route">
        {ORDER.map((id, i) => (
          <Stop key={id} id={id} n={i + 1} onOpen={onOpen} />
        ))}
      </ol>
      {open ? createPortal(<Lightbox id={open.id} index={open.index} onClose={onClose} onStep={onStep} />, document.body) : null}
    </section>
  )
}
