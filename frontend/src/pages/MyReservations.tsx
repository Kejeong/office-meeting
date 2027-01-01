import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from 'react';

import { api, ApiError } from '../api';
import { DayText } from '../DayText';
import { STATUS } from '../labels';
import { hasPassed, toMinute, useNow, type Now } from '../time';
import type { Reservation } from '../types';
import { useAction } from '../useAction';

const isLive = (r: Reservation) => r.status === 'CONFIRMED' || r.status === 'PENDING';
const isUpcoming = (r: Reservation, now: Now) => isLive(r) && !hasPassed(r.date, toMinute(r.endTime), now);

export function MyReservations() {
  const now = useNow();
  const [list, setList] = useState<Reservation[] | null>(null);
  const [open, setOpen] = useState<{ id: number; mode: 'edit' | 'cancel' } | null>(null);
  const [message, setMessage] = useState('');
  const [loadError, setLoadError] = useState('');

  const load = useCallback(async () => {
    try {
      setList(await api.myReservations());
      setLoadError('');
    } catch (e) {
      setLoadError((e as Error).message);
    }
  }, []);
  useEffect(() => void load(), [load]);

  async function finish(text: string) {
    setOpen(null);
    setMessage(text);
    await load();
  }

  /** 관리자가 먼저 취소했거나 시작 시각이 지난 예약이면 바뀐 목록을 다시 보여준다. */
  async function send(action: () => Promise<unknown>, done: string) {
    try {
      await action();
    } catch (e) {
      if (!(e instanceof ApiError) || !['RESERVATION_CLOSED', 'RESERVATION_ALREADY_STARTED'].includes(e.code)) throw e;
      return finish(`${e.message} 목록을 새로 불러왔습니다.`);
    }
    await finish(done);
  }

  // API는 늦은 예약부터 준다. 다가오는 예약은 가까운 것부터 보여준다
  const upcoming = (list ?? []).filter((r) => isUpcoming(r, now)).reverse();
  const past = (list ?? []).filter((r) => !isUpcoming(r, now));

  return (
    <main className="list-page">
      <div className="title-row">
        <h1>내 예약</h1>
        <a className="btn pri" href="#/">새로 예약하기</a>
      </div>
      {message && <p role="status" className="notice">{message}</p>}
      {loadError && <p role="alert" className="alert">{loadError}</p>}
      {list && (
        <>
          <h2>다가오는 예약</h2>
          <ul className="rows">
            {upcoming.map((r) => (
              <li key={r.id}>
                <Row r={r} now={now}>
                  {open?.id !== r.id && !hasPassed(r.date, toMinute(r.startTime), now) && (
                    <div className="actions">
                      <button className="btn" onClick={() => { setMessage(''); setOpen({ id: r.id, mode: 'edit' }); }}>수정</button>
                      <button className="btn dan" onClick={() => { setMessage(''); setOpen({ id: r.id, mode: 'cancel' }); }}>취소</button>
                    </div>
                  )}
                </Row>
                {open?.id === r.id && open.mode === 'edit' && (
                  <EditForm r={r} onBack={() => setOpen(null)} onSubmit={(title, description) => send(() => api.editReservation(r.id, title, description), '저장했습니다.')} />
                )}
                {open?.id === r.id && open.mode === 'cancel' && (
                  <CancelForm onBack={() => setOpen(null)} onSubmit={() => send(() => api.cancelReservation(r.id), `${r.title} 예약을 취소했습니다.`)} />
                )}
              </li>
            ))}
            {!upcoming.length && <li>다가오는 예약이 없습니다. <a href="#/">시간표에서 빈 회의실 찾기</a></li>}
          </ul>
          <h2>지난 예약과 취소된 예약</h2>
          <ul className="rows">
            {past.map((r) => <li key={r.id}><Row r={r} now={now} /></li>)}
            {!past.length && <li>지난 예약이 없습니다.</li>}
          </ul>
        </>
      )}
    </main>
  );
}

function Row({ r, now, children }: { r: Reservation; now: Now; children?: ReactNode }) {
  const done = r.status === 'CONFIRMED' && hasPassed(r.date, toMinute(r.endTime), now);
  const [name, color] = done ? ['이용 완료', 'gray'] : STATUS[r.status];
  const why =
    r.status === 'AUTO_CANCELLED' ? '시작 시각까지 승인되지 않아 자동으로 취소되었습니다.'
    : r.status === 'REJECTED' ? `거절 사유: ${r.reason}`
    : r.status === 'CANCELLED_BY_ADMIN' ? `취소 사유: ${r.reason}`
    : '';
  return (
    <div className="row">
      <div className="day">
        <strong><DayText date={r.date} /></strong>
        <div className="muted">{r.startTime}~{r.endTime}</div>
      </div>
      <div className="body">
        <div><strong>{r.title}</strong> <span className={`tag ${color}`}>{name}</span></div>
        <div>{r.placeName}</div>
        {r.description && <div className="muted small">{r.description}</div>}
        {why && <div className="why">{why}</div>}
      </div>
      {children}
    </div>
  );
}

interface EditProps {
  r: Reservation;
  onBack: () => void;
  onSubmit: (title: string, description: string) => Promise<void>;
}

function EditForm({ r, onBack, onSubmit }: EditProps) {
  const [title, setTitle] = useState(r.title);
  const [description, setDescription] = useState(r.description ?? '');
  const { busy, error, setError, run } = useAction();

  function submit(e: FormEvent) {
    e.preventDefault();
    if (!title.trim()) return setError('회의 제목을 입력해 주세요.');
    void run(() => onSubmit(title.trim(), description.trim()));
  }

  return (
    <form className="panel" onSubmit={submit}>
      <div>
        <label className="lab" htmlFor="edit-title">회의 제목</label>
        <input className="in" id="edit-title" maxLength={100} value={title} onChange={(e) => setTitle(e.target.value)} />
        {error && <div role="alert" className="field-error">{error}</div>}
      </div>
      <div>
        <label className="lab" htmlFor="edit-description">설명 (선택)</label>
        <textarea className="in" id="edit-description" rows={2} maxLength={1000} value={description} onChange={(e) => setDescription(e.target.value)} />
      </div>
      <div className="split">
        <span className="muted small">회의실이나 시간을 바꾸려면 취소한 뒤 다시 예약해 주세요.</span>
        <div className="actions">
          <button type="button" className="btn" onClick={onBack}>돌아가기</button>
          <button className="btn pri" disabled={busy}>저장</button>
        </div>
      </div>
    </form>
  );
}

function CancelForm({ onBack, onSubmit }: { onBack: () => void; onSubmit: () => Promise<void> }) {
  const { busy, error, run } = useAction();
  return (
    <div className="panel warn">
      <div className="split">
        <span>취소하면 이 시간을 다른 사람이 바로 예약할 수 있습니다.</span>
        <div className="actions">
          <button className="btn" onClick={onBack}>돌아가기</button>
          <button className="btn danf" disabled={busy}
            onClick={() => void run(onSubmit)}>예약 취소</button>
        </div>
      </div>
      {error && <div role="alert" className="field-error">{error}</div>}
    </div>
  );
}
