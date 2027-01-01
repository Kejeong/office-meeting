import { useEffect, useState, type FormEvent, type Ref } from 'react';

import { api, ApiError } from '../api';
import { DayText } from '../DayText';
import { AMENITY, STATUS } from '../labels';
import { ReasonForm } from '../ReasonForm';
import { durationText, hasPassed, toMinute, toTime, whenText, type Now } from '../time';
import type { AdminReservation, Place, Reservation, ReservationStatus, TimetableItem } from '../types';
import { useAction } from '../useAction';
import { isFree, latestEnd, SLOT } from './schedule';

export interface Detail {
  id: number;
  memberName: string;
  placeName: string;
  date: string;
  startTime: string;
  endTime: string;
  title: string;
  status: ReservationStatus;
}

export type Panel =
  | { mode: 'none' }
  | { mode: 'room'; placeId: string; conflict?: boolean }
  | { mode: 'book'; placeId: string; start: number; end: number }
  | { mode: 'done'; reservation: Reservation }
  | { mode: 'detail'; reservation: Detail };

interface Props {
  ref: Ref<HTMLElement>;
  panel: Panel;
  setPanel: (panel: Panel) => void;
  message: string;
  setMessage: (message: string) => void;
  admin: boolean;
  date: string;
  now: Now;
  places: Place[];
  items: Record<string, TimetableItem[]> | null;
  mine: Reservation[];
  pending: AdminReservation[];
  onChanged: () => void;
  onGoTo: (reservation: Detail) => void;
}

export function BoardPanel(props: Props) {
  const { ref, panel, setPanel, message, setMessage, places, onChanged } = props;
  // 시간이 겹쳐 다시 고를 때 적어 둔 내용이 사라지지 않게 여기에 둔다
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const place = panel.mode === 'room' || panel.mode === 'book' ? places.find((p) => p.id === panel.placeId) : undefined;

  function finish(text: string) {
    setPanel({ mode: 'none' });
    setMessage(text);
    onChanged();
  }

  return (
    <aside ref={ref} tabIndex={-1} aria-label="예약 정보" aria-live="polite">
      {message && <p role="status" className="notice">{message}</p>}
      {panel.mode === 'none' && <Todo {...props} />}
      {place && <PlaceInfo place={place} />}
      {panel.mode === 'room' && panel.conflict && (
        <div role="alert" className="alert">
          <strong>이미 예약된 시간입니다.</strong> 방금 다른 사람이 먼저 예약했습니다. 시간표에서 다른 시간을 골라 주세요.
        </div>
      )}
      {panel.mode === 'room' && place?.requiresApproval && (
        <p className="box yellow">승인이 필요한 회의실입니다. 관리자가 승인하면 예약이 확정됩니다.</p>
      )}
      {panel.mode === 'room' && place?.status === 'ACTIVE' && (
        <p className="muted">시간표에서 원하는 시간의 빈칸을 눌러 주세요.</p>
      )}
      {panel.mode === 'book' && place && (
        <BookForm {...props} place={place} start={panel.start} end={panel.end}
          title={title} setTitle={setTitle} description={description} setDescription={setDescription} />
      )}
      {panel.mode === 'done' && <Done reservation={panel.reservation} onClose={() => setPanel({ mode: 'none' })} onCancelled={finish} />}
      {panel.mode === 'detail' && <DetailView key={panel.reservation.id} {...props} reservation={panel.reservation} onFinish={finish} />}
    </aside>
  );
}

function Todo({ admin, now, mine, pending, onGoTo, items }: Props) {
  const list: Detail[] = admin
    ? pending.filter((r) => !hasPassed(r.date, toMinute(r.startTime), now))
    : mine
        .filter((r) => (r.status === 'CONFIRMED' || r.status === 'PENDING') && !hasPassed(r.date, toMinute(r.startTime), now))
        .map((r) => ({ ...r, memberName: '' }))
        .reverse();
  if (!items) return <p className="muted">불러오는 중입니다.</p>;
  return (
    <>
      <div>
        <h2>
          {admin ? (list.length ? `승인을 기다리는 신청 ${list.length}건` : '기다리는 신청이 없습니다')
            : list.length ? '내 다음 예약' : '다가오는 예약이 없습니다'}
        </h2>
        <p className="muted">{admin && list.length ? '시작 시각까지 처리하지 않으면 자동으로 취소됩니다.' : '예약하려면 시간표의 빈칸을 누르세요.'}</p>
      </div>
      <div>
        {list.map((r) => (
          <button key={r.id} className="todo" onClick={() => onGoTo(r)}>
            <strong><DayText date={r.date} /> {r.startTime}~{r.endTime}</strong>
            <span>{r.title}</span>
            <span className="muted small">{r.placeName}, {admin ? r.memberName : STATUS[r.status][0]}</span>
          </button>
        ))}
      </div>
    </>
  );
}

function PlaceInfo({ place }: { place: Place }) {
  return (
    <>
      <div>
        <h2 className="place-name">{place.name}</h2>
        <div className="muted">{place.building} {place.floor}층, {place.capacity}명까지</div>
      </div>
      <dl className="facts">
        <dt>장비</dt><dd>{place.amenities.map((a) => AMENITY[a]).join(', ') || '없음'}</dd>
        <dt>운영 시간</dt><dd>{place.operatingHours.start}~{place.operatingHours.end}</dd>
        <dt>최대 시간</dt><dd>{place.maxBookingMinutes ? durationText(place.maxBookingMinutes) : '제한 없음'}</dd>
        {place.note && <><dt>비고</dt><dd>{place.note}</dd></>}
      </dl>
      {place.status === 'MAINTENANCE' && <p className="box">점검 중이라 지금은 예약할 수 없습니다.</p>}
    </>
  );
}

interface BookProps extends Props {
  place: Place;
  start: number;
  end: number;
  title: string;
  setTitle: (value: string) => void;
  description: string;
  setDescription: (value: string) => void;
}

function BookForm({ place, start, end, date, now, items, title, setTitle, description, setDescription, setPanel, onChanged }: BookProps) {
  const { busy, error, setError, run } = useAction();
  // 다른 시간을 고르면 이전 시간의 오류를 지운다
  useEffect(() => setError(''), [start, end]);
  const slotFree = (m: number) => isFree(place, items?.[place.id] ?? [], date, m, now);
  const setTime = (s: number, e: number) => setPanel({ mode: 'book', placeId: place.id, start: s, end: e });

  // 고르는 사이 자리가 없어져도 고른 값은 목록에 남겨, 화면과 보내는 값이 달라지지 않게 한다
  const slots = Array.from({ length: (24 * 60) / SLOT + 1 }, (_, i) => i * SLOT);
  const last = latestEnd(place, start, slotFree);
  const starts = slots.filter((m) => m === start || slotFree(m));
  const ends = slots.filter((m) => m === end || (m > start && m <= last));

  function submit(e: FormEvent) {
    e.preventDefault();
    if (!title.trim()) return setError('회의 제목을 입력해 주세요.');
    void run(async () => {
      try {
        const reservation = await api.book({
          placeId: place.id, date, startTime: toTime(start), endTime: toTime(end),
          title: title.trim(), description: description.trim(),
        });
        setTitle('');
        setDescription('');
        setPanel({ mode: 'done', reservation });
      } catch (e) {
        if (!(e instanceof ApiError) || e.code !== 'TIME_ALREADY_BOOKED') throw e;
        setPanel({ mode: 'room', placeId: place.id, conflict: true });
      }
      onChanged();
    });
  }

  return (
    <form onSubmit={submit}>
      <div className="two">
        <div>
          <label className="lab" htmlFor="start">시작</label>
          <select className="in" id="start" value={start} onChange={(e) => {
            const s = Number(e.target.value);
            setTime(s, Math.min(s + end - start, latestEnd(place, s, slotFree)));
          }}>
            {starts.map((m) => <option key={m} value={m}>{toTime(m)}</option>)}
          </select>
        </div>
        <div>
          <label className="lab" htmlFor="end">종료 ({durationText(end - start)})</label>
          <select className="in" id="end" value={end} onChange={(e) => setTime(start, Number(e.target.value))}>
            {ends.map((m) => <option key={m} value={m}>{toTime(m)}</option>)}
          </select>
        </div>
      </div>
      <div>
        <label className="lab" htmlFor="title">회의 제목</label>
        <input className="in" id="title" maxLength={100} placeholder="예: 주간 회의" value={title}
          onChange={(e) => { setTitle(e.target.value); setError(''); }} />
        {error && <div role="alert" className="field-error">{error}</div>}
      </div>
      <div>
        <label className="lab" htmlFor="description">설명 (선택)</label>
        <textarea className="in" id="description" rows={2} maxLength={1000} value={description} onChange={(e) => setDescription(e.target.value)} />
      </div>
      <p className={place.requiresApproval ? 'box yellow' : 'box blue'}>
        <strong>{whenText({ date, startTime: toTime(start), endTime: toTime(end) })} {place.name}</strong>
        {place.requiresApproval
          ? '신청하면 승인 대기가 되고, 관리자가 승인해야 확정됩니다. 시작 시각까지 승인되지 않으면 자동으로 취소됩니다.'
          : '누르면 바로 확정됩니다.'}
      </p>
      <button className="btn pri tall" disabled={busy}>{place.requiresApproval ? '예약 신청하기' : '예약하기'}</button>
    </form>
  );
}

interface DoneProps {
  reservation: Reservation;
  onClose: () => void;
  onCancelled: (message: string) => void;
}

function Done({ reservation: r, onClose, onCancelled }: DoneProps) {
  const { busy, error, run } = useAction();
  const pending = r.status === 'PENDING';
  return (
    <>
      <div>
        <h2>{pending ? '신청했습니다' : '예약했습니다'}</h2>
        <p className="muted">
          {pending ? '관리자가 승인하면 확정됩니다. 결과는 내 예약에서 확인할 수 있습니다.' : '바로 확정되었습니다. 시작 전까지 내 예약에서 취소할 수 있습니다.'}
        </p>
      </div>
      <dl className="facts">
        <dt>회의실</dt><dd>{r.placeName}</dd>
        <dt>시간</dt><dd>{whenText(r)}</dd>
        <dt>제목</dt><dd>{r.title}</dd>
      </dl>
      {error && <div role="alert" className="alert">{error}</div>}
      <a className="btn" href="#/my">내 예약 보기</a>
      <div className="two">
        <button className="btn dan" disabled={busy}
          onClick={() => void run(async () => {
            await api.cancelReservation(r.id);
            onCancelled(`방금 한 ${pending ? '신청을' : '예약을'} 취소했습니다. 이 시간은 다시 비었습니다.`);
          })}>
          {pending ? '신청 취소' : '예약 취소'}
        </button>
        <button className="btn" onClick={onClose}>닫기</button>
      </div>
    </>
  );
}

interface DetailProps extends Props {
  reservation: Detail;
  onFinish: (message: string) => void;
}

function DetailView({ reservation, admin, now, date, items, mine, onChanged, onFinish }: DetailProps) {
  const { busy, error, setError, run: runAction } = useAction();
  const [ask, setAsk] = useState<'reject' | 'cancel' | null>(null);

  // 다른 사람이 먼저 처리해서 실패했다면 바뀐 상태를 다시 읽는다
  const run = (action: () => Promise<void>) => runAction(async () => {
    try {
      await action();
    } catch (e) {
      onChanged();
      throw e;
    }
  });

  // 열어 둔 사이 바뀐 상태는 새로 읽은 값을 따른다. 시간표에는 승인 대기와 확정만 있으므로, 없으면 거절되거나 취소된 것이다
  const loaded = date === reservation.date && items ? Object.values(items).flat() : null;
  const latest = loaded?.find((x) => x.id === reservation.id);
  const own = mine.find((x) => x.id === reservation.id);
  const closed = loaded !== null && !latest;
  const r = {
    ...reservation,
    status: own?.status ?? latest?.status ?? reservation.status,
    memberName: reservation.memberName || (latest?.memberName ?? ''),
  };
  const started = hasPassed(r.date, toMinute(r.startTime), now);
  const ended = hasPassed(r.date, toMinute(r.endTime), now);
  const [statusName, color] = STATUS[r.status];

  return (
    <>
      <div>
        <h2>{r.title}</h2>
        {(!closed || own) && <span className={`tag ${color}`}>{statusName}</span>}
      </div>
      {closed && <p className="box">이미 거절되거나 취소된 예약입니다.</p>}
      <dl className="facts">
        <dt>예약자</dt><dd>{r.memberName}</dd>
        <dt>회의실</dt><dd>{r.placeName}</dd>
        <dt>시간</dt><dd>{whenText(r)}</dd>
      </dl>
      {error && !closed && !ask && <div role="alert" className="alert">{error}</div>}
      {admin && !closed && !ask && r.status === 'PENDING' && !started && (
        <div className="two">
          <button className="btn pri" disabled={busy}
            onClick={() => void run(async () => {
              await api.approveReservation(r.id);
              onFinish(`${r.memberName} 님의 신청을 승인했습니다.`);
            })}>승인</button>
          <button className="btn dan" disabled={busy} onClick={() => { setError(''); setAsk('reject'); }}>거절</button>
        </div>
      )}
      {admin && !closed && !ask && r.status === 'CONFIRMED' && !ended && (
        <button className="btn dan" onClick={() => { setError(''); setAsk('cancel'); }}>사유를 적고 취소</button>
      )}
      {ask && !closed && (
        <ReasonForm
          label={ask === 'reject' ? '거절 사유' : '취소 사유'}
          submitText={ask === 'reject' ? '신청 거절' : '예약 취소'}
          busy={busy}
          error={error}
          onBack={() => { setError(''); setAsk(null); }}
          onSubmit={(reason) => void run(async () => {
            if (ask === 'reject') await api.rejectReservation(r.id, reason);
            else await api.cancelByAdmin(r.id, reason);
            onFinish(`${ask === 'reject' ? '신청을 거절했습니다.' : '예약을 취소했습니다.'} 이 시간은 다시 예약할 수 있습니다.`);
          })}
        />
      )}
      {own && <a className="btn" href="#/my">{started || closed ? '내 예약에서 보기' : '내 예약에서 수정하거나 취소하기'}</a>}
    </>
  );
}
