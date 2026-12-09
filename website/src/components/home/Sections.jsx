import { useLang } from '../../i18n.jsx'
import { asset } from '../../lib/asset.js'
import { Link } from '../../router.jsx'
import { LATER } from '../../shots.js'

/** What Lullvane is, in a few lines. */
export function About() {
  const t = useLang().copy.home.about
  return (
    <section id="about" className="about reveal" aria-labelledby="about-title">
      <h2 id="about-title" className="section-title">
        {t.title}
      </h2>
      <p className="section-lead">{t.body}</p>
      <ul className="facts">
        {t.facts.map((fact) => (
          <li key={fact}>{fact}</li>
        ))}
      </ul>
    </section>
  )
}

function Far({ id, children }) {
  const t = useLang().copy.home.later[id]
  return (
    <article className="far reveal">
      <div className="far-pic">
        <img src={asset(LATER[id])} alt="" width="1600" height="900" loading="lazy" decoding="async" draggable="false" />
      </div>
      <div className="far-text">
        <h3 className="far-title">{t.title}</h3>
        <p className="far-body">{t.body}</p>
        {children}
        <p className="stop-more">
          <Link to={id === 'dungeons' ? '/wiki/dungeons' : '/wiki/lore'}>{t.more}</Link>
        </p>
      </div>
    </article>
  )
}

/** Further on: what waits once the island is yours. Two glimpses, the rest is the wiki's. */
export function Later() {
  const { copy } = useLang()
  const boss = copy.game.bosses.find((b) => b.name === 'The Frostbound')
  return (
    <section id="later" className="later" aria-labelledby="later-title">
      <h2 id="later-title" className="section-title reveal">
        {copy.home.later.title}
      </h2>
      <div className="later-grid">
        <Far id="dungeons">
          {boss ? (
            <div className="bossbar">
              <p className="bossbar-name">{boss.name}</p>
              <span
                className="bossbar-track"
                style={{
                  backgroundImage: `url(${asset(`ui/${boss.color}_background.png`)})`,
                }}
              >
                <span
                  className="bossbar-fill"
                  style={{
                    backgroundImage: `url(${asset(`ui/${boss.color}_progress.png`)})`,
                  }}
                />
              </span>
              <p className="bossbar-line">{boss.line}</p>
            </div>
          ) : null}
        </Far>
        <Far id="exile" />
      </div>
    </section>
  )
}
