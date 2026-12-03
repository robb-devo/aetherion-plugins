/** The Lullvane mark (the L with the dragon, same as the server icon), shown inside the dark tiles of the sidebar and login. */
export function HelmMark({ size = 20 }: { size?: number }) {
  return <img src={`${import.meta.env.BASE_URL}brand-mark.png`} width={size} height={size} alt="" aria-hidden draggable={false} />;
}
