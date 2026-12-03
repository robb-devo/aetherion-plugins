/** The Lullvane Bridge mark: an L with a small star where a lantern would hang. Same shape as the app icons. */
export function HelmMark({ size = 20 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="12 8 44 44" fill="currentColor" aria-hidden>
      <path d="M23 13.5V46.5H43.5" fill="none" stroke="currentColor" strokeWidth={7.2} strokeLinecap="round" strokeLinejoin="round" />
      <path d="M43.5 12.5 45.7 19.3 52.5 21.5 45.7 23.7 43.5 30.5 41.3 23.7 34.5 21.5 41.3 19.3Z" />
    </svg>
  );
}
