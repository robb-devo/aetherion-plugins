import { asset } from '../lib/asset.js'

/** The mark as an image: nav, footer, chrome. Files live in public/brand/. */
export function BrandImg({ className = 'h-8 w-8', tile = false, alt = '' }) {
  return <img src={asset(tile ? 'brand/lullvane-mark-256.png' : 'brand/lullvane-mark-128.png')} alt={alt} className={className} draggable="false" />
}
