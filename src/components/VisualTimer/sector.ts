/**
 * SVG path for a pie sector starting at 12 o'clock and sweeping clockwise by `deg` (screen y down).
 * 0 → empty path, >= 360 → full disc.
 */
export function sectorPath(deg: number, r: number): string {
  if (deg <= 0.01) return '';
  if (deg >= 359.99) return `M0,${-r}A${r},${r} 0 1 1 0,${r}A${r},${r} 0 1 1 0,${-r}Z`;
  const rad = (deg * Math.PI) / 180;
  const x = (Math.sin(rad) * r).toFixed(3);
  const y = (-Math.cos(rad) * r).toFixed(3);
  const large = deg > 180 ? 1 : 0;
  return `M0,0L0,${-r}A${r},${r} 0 ${large} 1 ${x},${y}Z`;
}
