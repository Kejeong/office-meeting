import { hasPassed, toMinute, toTime, type Now } from '../time';
import type { Place, TimetableItem } from '../types';

export const SLOT = 30;

/** 시간표의 한 칸(30분)을 예약할 수 있는지. 최종 확인은 서버가 한다. */
export function isFree(place: Place, items: TimetableItem[], date: string, minute: number, now: Now): boolean {
  return place.status === 'ACTIVE'
    && minute >= toMinute(place.operatingHours.start)
    && minute + SLOT <= toMinute(place.operatingHours.end)
    && !hasPassed(date, minute, now)
    && !items.some((x) => minute < toMinute(x.endTime) && minute + SLOT > toMinute(x.startTime));
}

/** start부터 이어서 예약할 수 있는 가장 늦은 종료 시각 */
export function latestEnd(place: Place, start: number, slotFree: (minute: number) => boolean): number {
  const max = place.maxBookingMinutes ?? Infinity;
  let end = start;
  while (slotFree(end) && end + SLOT - start <= max) end += SLOT;
  return end;
}

/** 오늘 시간표로 지금 비어 있는지 알려준다. */
export function usageNow(place: Place, items: TimetableItem[], now: Now): { free: boolean; text: string } {
  if (place.status === 'MAINTENANCE') return { free: false, text: '점검 중' };
  const close = toMinute(place.operatingHours.end);
  if (now.minute < toMinute(place.operatingHours.start) || now.minute >= close) {
    return { free: false, text: '운영 시간 아님' };
  }
  const sorted = items
    .map((x) => ({ start: toMinute(x.startTime), end: toMinute(x.endTime) }))
    .sort((a, b) => a.start - b.start);
  let usedUntil = now.minute;
  for (const x of sorted) if (x.start <= usedUntil && x.end > usedUntil) usedUntil = x.end;
  if (usedUntil > now.minute) return { free: false, text: `사용 중, ${toTime(usedUntil)}까지` };
  const next = sorted.find((x) => x.start > now.minute);
  return { free: true, text: `지금 비어 있음, ${toTime(next?.start ?? close)}까지` };
}
