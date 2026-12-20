/** A frame scheduler: calls `cb` every frame until the returned stop function is called. */
export type Ticker = (cb: () => void) => () => void;

export const rafTicker: Ticker = (cb) => {
  let id = 0;
  let alive = true;
  const loop = () => {
    if (!alive) return;
    cb();
    if (alive) id = requestAnimationFrame(loop);
  };
  id = requestAnimationFrame(loop);
  return () => {
    alive = false;
    cancelAnimationFrame(id);
  };
};
