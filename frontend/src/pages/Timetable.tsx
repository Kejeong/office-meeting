import { useEffect, useRef } from 'react';

import { dayClass } from '../holidays';
import { durationText, toMinute, toTime, type Now } from '../time';
import type { Place, TimetableItem } from '../types';
import type { Panel } from './BoardPanel';
import { isFree, SLOT, usageNow } from './schedule';

interface Props {
  places: Place[];
  /** 조건에 맞지 않는 장소. 보이지 않는 줄로 자리만 차지해, 조건을 바꿔도 시간표 높이가 그대로다 */
  excluded: Place[];
  /** 조건에 맞는 곳은 있지만 지금 빈 곳이 없다 */
  noneFree: boolean;
  loading: boolean;
  items: Record<string, TimetableItem[]> | null;
  mineIds: Set<number>;
  date: string;
  now: Now;
  wholeDay: boolean;
  panel: Panel;
  onRoom: (place: Place) => void;
  onPick: (place: Place, minute: number) => void;
  onOpen: (place: Place, item: TimetableItem) => void;
}

const SLOT_WIDTH = 31;
const ROOM_WIDTH = 196;

export function Timetable({ places, excluded, noneFree, loading, items, mineIds, date, now, wholeDay, panel, onRoom, onPick, onOpen }: Props) {
  const from = wholeDay ? 0 : 8 * 60;
  const to = wholeDay ? 24 * 60 : 20 * 60;
  const span = to - from;
  const left = (minute: number) => `${((minute - from) / span) * 100}%`;
  const today = date === now.date;
  const nowVisible = today && now.minute >= from && now.minute < to;
  const slots = Array.from({ length: span / SLOT }, (_, i) => from + i * SLOT);

  // 시간표가 화면보다 넓으면 오늘은 지금 시각부터, 다른 날로 옮기면 처음부터 보이게 한다
  const scroller = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (scroller.current) scroller.current.scrollLeft = today ? ((now.minute - from) / SLOT) * SLOT_WIDTH - 20 : 0;
    // 시간이 흐를 때마다 스크롤을 옮기지 않도록 표시 범위가 바뀌거나 오늘과 다른 날을 오갈 때만 실행한다
  }, [from, today]);

  function block(place: Place, item: TimetableItem, index: number) {
    const start = toMinute(item.startTime);
    const end = toMinute(item.endTime);
    const a = Math.max(start, from);
    const b = Math.min(end, to);
    if (a >= b) return null;
    const pending = item.status === 'PENDING';
    const mine = item.id !== null && mineIds.has(item.id);
    const status = pending ? '승인 대기' : '확정';
    const label = `${place.name} ${item.memberName} ${item.startTime}부터 ${item.endTime}까지 ${status}`;
    const selected = panel.mode === 'detail' && item.id !== null && panel.reservation.id === item.id;
    return (
      <button key={index} disabled={item.id === null} aria-label={label} title={label}
        className={`blk ${pending ? 'pending' : mine ? 'mine' : 'other'}${selected ? ' selected' : ''}`}
        style={{ left: `calc(${left(a)} + 2px)`, width: `calc(${((b - a) / span) * 100}% - 3px)` }}
        onClick={() => onOpen(place, item)}>
        <strong>{item.memberName}</strong>
        {b - a > SLOT && (
          <>
            <span>{item.title ?? (b - a > 60 ? `${item.startTime}~${item.endTime}` : '')}</span>
            <span className="status">{status}</span>
          </>
        )}
      </button>
    );
  }

  return (
    <div className="grid">
      <div className="scroller" ref={scroller}>
        <div style={{ minWidth: ROOM_WIDTH + slots.length * SLOT_WIDTH }}>
          <div className={`hours ${dayClass(date)}`}>
            <div className="room">회의실</div>
            <div className="track">
              {slots.filter((m) => m % 60 === 0).map((m) => <span key={m} className="hour" style={{ left: left(m) }}>{toTime(m)}</span>)}
              {nowVisible && <span className="now-label" style={{ left: left(now.minute) }}>지금 {toTime(now.minute)}</span>}
            </div>
          </div>
          {[...places, ...excluded].map((place) => {
            const reserved = items?.[place.id] ?? [];
            const usage = today && items ? usageNow(place, reserved, now) : null;
            const chosen = (panel.mode === 'room' || panel.mode === 'book') && panel.placeId === place.id;
            const maintenance = place.status === 'MAINTENANCE';
            return (
              <div key={place.id} className={excluded.includes(place) ? 'place excluded' : 'place'}>
                <button className={chosen ? 'room chosen-room' : 'room'} onClick={() => onRoom(place)} aria-label={`${place.name} 정보 보기${place.requiresApproval ? ', 승인 필요' : ''}`}>
                  <strong>{place.name}{place.requiresApproval && <> <span className="tag yellow">승인 필요</span></>}</strong>
                  <span>{place.building} {place.floor}층, {place.capacity}명</span>
                  {usage ? <span className={usage.free ? 'usage free' : 'usage'}>{usage.text}</span>
                    : maintenance && <span className="usage">점검 중</span>}
                </button>
                <div className="track" style={{ gridTemplateColumns: `repeat(${slots.length}, minmax(0, 1fr))` }}>
                  {slots.map((m) => {
                    const free = items !== null && isFree(place, reserved, date, m, now);
                    return (
                      <button key={m} className={`cell${m % 60 ? '' : ' hour-line'}`} disabled={!free}
                        aria-label={`${place.name} ${toTime(m)} ${free ? '선택' : '예약 불가'}`} onClick={() => onPick(place, m)} />
                    );
                  })}
                  {reserved.map((item, i) => block(place, item, i))}
                  {panel.mode === 'book' && panel.placeId === place.id && panel.end > from && panel.start < to && (
                    <div className="picked" style={{
                      left: left(Math.max(panel.start, from)),
                      width: `${((Math.min(panel.end, to) - Math.max(panel.start, from)) / span) * 100}%`,
                    }}>
                      {panel.end - panel.start > 60 ? `${toTime(panel.start)}~${toTime(panel.end)}` : durationText(panel.end - panel.start)}
                    </div>
                  )}
                  {maintenance && <div className="maintenance"><span>점검 중이라 예약할 수 없습니다. {place.note}</span></div>}
                  {nowVisible && <div className="now-line" aria-hidden="true" style={{ left: left(now.minute) }} />}
                </div>
              </div>
            );
          })}
        </div>
      </div>
      <div role="status">
        {!places.length && !loading && (
          <div className="empty no-match">
            <strong>{noneFree ? '지금 비어 있는 회의실이 없습니다' : '조건에 모두 맞는 회의실이 없습니다'}</strong>
            <div className="muted">{noneFree ? '시간표에서 다른 시간을 보려면 지금 빈 곳만을 끄세요.' : '인원을 줄이거나 장비를 하나씩 빼 보세요.'}</div>
          </div>
        )}
      </div>
    </div>
  );
}
