import { useEffect } from 'react'
import Hero from '../components/home/Hero.jsx'
import Join, { JoinDock } from '../components/home/Join.jsx'
import Journey from '../components/home/Journey.jsx'
import { About, Later } from '../components/home/Sections.jsx'
import { useLang } from '../i18n.jsx'

/** Things fade in once as they come into view; that is all the motion there is. */
function useReveal(key) {
  useEffect(() => {
    const items = [...document.querySelectorAll('.reveal:not(.is-in)')]
    if (!('IntersectionObserver' in window)) {
      items.forEach((el) => el.classList.add('is-in'))
      return undefined
    }
    const io = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue
          entry.target.classList.add('is-in')
          io.unobserve(entry.target)
        }
      },
      { rootMargin: '0px 0px -6% 0px', threshold: 0.08 },
    )
    items.forEach((el) => io.observe(el))
    return () => io.disconnect()
  }, [key])
}

/**
 * The home page walks the way a new player goes: the lobby, Morningbell, the main island, the skill isles,
 * pets, your own island, then what lies further on. Every picture is a real screenshot (shots.js).
 * Anything deeper belongs in the wiki, not here.
 */
export default function Home() {
  const { copy, lang } = useLang()
  useEffect(() => {
    document.title = copy.meta.title
  }, [copy.meta.title])
  useReveal(lang)

  return (
    <main className="home">
      <Hero />
      <About />
      <Journey />
      <Later />
      <Join />
      <JoinDock />
    </main>
  )
}
