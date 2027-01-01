import { useEffect, useRef, useState } from 'react';

import { api, type PlaceFilter } from '../api';
import { DayText } from '../DayText';
import { AMENITY } from '../labels';
import { addDays, useNow } from '../time';
import type { AdminReservation, Amenity, Place, Reservation, TimetableItem } from '../types';
import { BoardPanel, type Panel } from './BoardPanel';
import { isFree, latestEnd, usageNow } from './schedule';
import { Timetable } from './Timetable';

const NO_FILTER: PlaceFilter = { building: '', minCapacity: '', amenities: [] };

interface Props {
  admin: boolean;
  onChange: () => Promise<void>;
}

export function Board({ admin, onChange }: Props) {
  const now = useNow();
  const [date, setDate] = useState(now.date);
  const [places, setPlaces] = useState<Place[]>([]);
  const [filter, setFilter] = useState(NO_FILTER);
  const [found, setFound] = useState<Place[] | null>(null);
  const [onlyFree, setOnlyFree] = useState(false);
  const [wholeDay, setWholeDay] = useState(false);
  const [day, setDay] = useState<{ date: string; items: Record<string, TimetableItem[]> } | null>(null);
  const [mine, setMine] = useState<Reservation[]>([]);
  const [pending, setPending] = useState<AdminReservation[]>([]);
  const [panel, setPanel] = useState<Panel>({ mode: 'none' });
  const [message, setMessage] = useState('');
  const [loadError, setLoadError] = useState('');
  const [filterError, setFilterError] = useState('');
  const [version, setVersion] = useState(0);
  const panelRef = useRef<HTMLElement>(null);
  const dateInput = useRef<HTMLInputElement>(null);

  /** 늘 지금 고른 날짜와 조건으로 다시 읽는다. 처리하는 사이 날짜를 바꿔도 이전 날짜를 읽지 않는다. */
  const reload = () => setVersion((v) => v + 1);

  // 1분마다 다시 읽어 다른 사람의 예약과 자동 취소를 반영한다
  useEffect(() => {
    const timer = setInterval(reload, 60_000);
    return () => clearInterval(timer);
  }, []);

  useEffect(() => {
    let current = true;
    async function load() {
      const allPlaces = await api.places();
      const [tables, myList, pendingList] = await Promise.all([
        Promise.all(allPlaces.map((p) => api.timetable(p.id, date))),
        api.myReservations(),
        admin ? api.pendingReservations() : [],
      ]);
      if (!current) return;
      setPlaces(allPlaces);
      setDay({ date, items: Object.fromEntries(allPlaces.map((p, i) => [p.id, tables[i]])) });
      setMine(myList);
      setPending(pendingList);
      setLoadError('');
    }
    load().catch((e: Error) => current && setLoadError(e.message));
    return () => { current = false; };
  }, [date, admin, version]);

  const filtering = filter.building !== '' || filter.minCapacity !== '' || filter.amenities.length > 0;
  useEffect(() => {
    setFilterError('');
    if (!filtering) return setFound(null);
    let current = true;
    api.places(filter).then(
      (result) => current && setFound(result),
      (e: Error) => {
        if (!current) return;
        // 이전 조건의 결과가 새 조건의 결과처럼 보이지 않게 비운다
        setFound(null);
        setFilterError(e.message);
      },
    );
    return () => { current = false; };
  }, [filter, filtering, version]);

  const today = date === now.date;
  const items = day?.date === date ? day.items : null;
  const onlyFreeOn = onlyFree && today;
  // 첫 결과가 올 때까지는 보던 목록을 그대로 둔다. 조회에 실패하면 비운다
  const matched = filtering ? (found ?? (filterError ? [] : places)) : places;
  const freeNow = matched.filter((p) => items && usageNow(p, items[p.id] ?? [], now).free);
  const visible = onlyFreeOn ? freeNow : matched;
  const visibleIds = new Set(visible.map((p) => p.id));

  // value로 묶으면 직접 입력하는 중간에 값이 되돌아가므로, 날짜가 바뀐 뒤에만 맞춘다
  function syncDateInput(next: string) {
    if (dateInput.current && dateInput.current.value !== next) dateInput.current.value = next;
  }
  useEffect(() => syncDateInput(date), [date]);

  /** 키보드로도 바로 이어서 쓸 수 있게 정보로 옮긴다. 좁은 화면에서 시간표 아래로 내려가 있으면 스크롤도 한다. */
  function show(next: Panel) {
    setPanel(next);
    setMessage('');
    setTimeout(() => {
      const element = panelRef.current;
      if (!element) return;
      element.focus({ preventScroll: true });
      const { top, bottom } = element.getBoundingClientRect();
      if (top > window.innerHeight - 150 || bottom < 0) element.scrollIntoView({ block: 'start' });
    }, 50);
  }

  function goTo(next: string) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(next)) return;
    setDate(next);
    syncDateInput(next);
    setPanel({ mode: 'none' });
    setMessage('');
  }

  function pick(place: Place, minute: number) {
    const reserved = items?.[place.id] ?? [];
    const slotFree = (m: number) => isFree(place, reserved, date, m, now);
    // 고른 시간의 뒤쪽 빈칸을 누르면 거기까지 늘린다
    if (panel.mode === 'book' && panel.placeId === place.id && minute >= panel.end
      && minute + 30 <= latestEnd(place, panel.start, slotFree)) {
      return setPanel({ ...panel, end: minute + 30 });
    }
    show({ mode: 'book', placeId: place.id, start: minute, end: Math.min(minute + 60, latestEnd(place, minute, slotFree)) });
  }

  function changed() {
    reload();
    void onChange();
  }

  return (
    <main className="board">
      <div className="date-row">
        <h1><DayText date={date} />{today && ', 오늘'}</h1>
        <div className="actions">
          <button className="btn icon" aria-label="이전 날" onClick={() => goTo(addDays(date, -1))}><Arrow d="M11 4 6 9l5 5" /></button>
          <button className="btn" onClick={() => goTo(now.date)}>오늘</button>
          <button className="btn icon" aria-label="다음 날" onClick={() => goTo(addDays(date, 1))}><Arrow d="m7 4 5 5-5 5" /></button>
          <input ref={dateInput} className="in date" type="date" aria-label="날짜 고르기" max="9999-12-31" defaultValue={date} onChange={(e) => goTo(e.target.value)} />
        </div>
        {admin && items && !today && (
          <p className="lead">
            {date < now.date ? '지난 날짜입니다. 예약 기록만 볼 수 있습니다.' : '빈칸을 눌러 예약할 시간을 고르세요.'}
          </p>
        )}
      </div>
      {(loadError || filterError) && (
        <p role="alert" className="alert">{loadError || filterError} <button className="link" onClick={reload}>다시 시도</button></p>
      )}
      <div className="columns">
        <section aria-label="회의실 시간표" className="timetable">
          <div className="filters">
            <div>
              <label htmlFor="building">건물</label>
              <select className="in" id="building" value={filter.building} onChange={(e) => setFilter({ ...filter, building: e.target.value })}>
                <option value="">전체</option>
                {[...new Set(places.map((p) => p.building))].map((b) => <option key={b}>{b}</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="capacity">인원</label>
              <input className="in" id="capacity" inputMode="numeric" value={filter.minCapacity} placeholder="제한 없음"
                onChange={(e) => setFilter({ ...filter, minCapacity: e.target.value.replace(/\D/g, '').slice(0, 4) })} />
              <span>명 이상</span>
            </div>
            <div role="group" aria-label="필요한 장비">
              <span className="name">장비</span>
              {(Object.keys(AMENITY) as Amenity[]).map((a) => {
                const on = filter.amenities.includes(a);
                return (
                  <button key={a} className={on ? 'btn chosen' : 'btn'} aria-pressed={on}
                    onClick={() => setFilter({ ...filter, amenities: on ? filter.amenities.filter((x) => x !== a) : [...filter.amenities, a] })}>
                    {AMENITY[a]}
                  </button>
                );
              })}
            </div>
            {/* 조건 지우기는 쓰지 않을 때도 자리를 남겨 높이가 달라지지 않게 한다. 혼자 다음 줄로 밀려 빈 줄이 생기지 않게 앞 버튼과 묶는다 */}
            <div>
              <button className={onlyFreeOn ? 'btn chosen' : 'btn'} aria-pressed={onlyFreeOn} disabled={!today}
                onClick={() => setOnlyFree(!onlyFree)}>지금 빈 곳만</button>
              <button className="link" style={{ visibility: filtering || onlyFreeOn ? 'visible' : 'hidden' }}
                onClick={() => { setFilter(NO_FILTER); setOnlyFree(false); document.getElementById('building')?.focus(); }}>조건 지우기</button>
            </div>
          </div>
          <Timetable
            places={visible}
            excluded={places.filter((p) => !visibleIds.has(p.id))}
            noneFree={onlyFreeOn && matched.length > 0}
            loading={!items || (filtering && !found)}
            items={items}
            mineIds={new Set(mine.map((r) => r.id))}
            date={date}
            now={now}
            wholeDay={wholeDay}
            panel={panel}
            onRoom={(p) => show({ mode: 'room', placeId: p.id })}
            onPick={pick}
            onOpen={(p, item) => show({ mode: 'detail', reservation: { ...item, id: item.id!, title: item.title ?? '', date, placeName: p.name } })}
          />
          <div className="legend">
            <div>
              <span><i className="free" />예약 가능</span>
              <span><i className="mine" />내 예약 확정</span>
              <span><i className="other" />다른 사람 예약 확정</span>
              <span><i className="pending" />승인 대기</span>
              <span><i className="closed" />예약 불가</span>
            </div>
            <label><input type="checkbox" checked={wholeDay} onChange={(e) => setWholeDay(e.target.checked)} />24시간 전체 보기</label>
          </div>
        </section>
        <BoardPanel
          ref={panelRef}
          panel={panel}
          setPanel={setPanel}
          message={message}
          setMessage={setMessage}
          admin={admin}
          date={date}
          now={now}
          places={places}
          items={items}
          mine={mine}
          pending={pending}
          onChanged={changed}
          onGoTo={(reservation) => { setDate(reservation.date); show({ mode: 'detail', reservation }); }}
        />
      </div>
    </main>
  );
}

function Arrow({ d }: { d: string }) {
  return (
    <svg width="18" height="18" viewBox="0 0 18 18" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true"><path d={d} /></svg>
  );
}
