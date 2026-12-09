export type SortDirection = 'asc' | 'desc';

export interface SortState<Key extends string> {
  key: Key;
  direction: SortDirection;
}

export function nextSort<Key extends string>(current: SortState<Key>, key: Key): SortState<Key> {
  if (current.key === key) {
    return { key, direction: current.direction === 'asc' ? 'desc' : 'asc' };
  }
  return { key, direction: 'asc' };
}

export function compareValues(left: unknown, right: unknown): number {
  if (typeof left === 'number' && typeof right === 'number') {
    return left - right;
  }
  const leftText = String(left ?? '');
  const rightText = String(right ?? '');
  const leftDate = Date.parse(leftText);
  const rightDate = Date.parse(rightText);
  if (!Number.isNaN(leftDate) && !Number.isNaN(rightDate) && leftText.includes('-')) {
    return leftDate - rightDate;
  }
  return leftText.localeCompare(rightText, 'fr');
}

export function sortedBy<Key extends string, Item>(
  items: readonly Item[],
  sort: SortState<Key>,
  valueOf: (item: Item, key: Key) => unknown,
): Item[] {
  const factor = sort.direction === 'asc' ? 1 : -1;
  return [...items].sort(
    (a, b) => factor * compareValues(valueOf(a, sort.key), valueOf(b, sort.key)),
  );
}
