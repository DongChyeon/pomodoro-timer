import { describe, expect, it } from 'vitest';
import { sectorPath } from './sector';

describe('sectorPath', () => {
  it('is empty at 0', () => {
    expect(sectorPath(0, 70)).toBe('');
  });
  it('draws a quarter ending at 3 o’clock with the small arc', () => {
    expect(sectorPath(90, 70)).toBe('M0,0L0,-70A70,70 0 0 1 70.000,-0.000Z');
  });
  it('uses the large arc past 180°', () => {
    expect(sectorPath(270, 70)).toContain(' 0 1 1 -70.000,');
  });
  it('is a full disc at 360', () => {
    expect(sectorPath(360, 70)).toBe('M0,-70A70,70 0 1 1 0,70A70,70 0 1 1 0,-70Z');
  });
});
