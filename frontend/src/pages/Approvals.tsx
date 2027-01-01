import { useCallback, useEffect, useState } from 'react';

import { api } from '../api';
import { DayText } from '../DayText';
import { ReasonForm } from '../ReasonForm';
import { useNow } from '../time';
import type { AdminReservation } from '../types';
import { useAction } from '../useAction';

export function Approvals({ onChange }: { onChange: () => Promise<void> }) {
  const now = useNow();
  const [list, setList] = useState<AdminReservation[] | null>(null);
  const [rejecting, setRejecting] = useState<number | null>(null);
  const [message, setMessage] = useState('');
  const [loadError, setLoadError] = useState('');
  const { busy, error, setError, run } = useAction();

  const load = useCallback(async () => {
    try {
      setList(await api.pendingReservations());
      setLoadError('');
    } catch (e) {
      setLoadError((e as Error).message);
    }
  }, []);
  useEffect(() => void load(), [load]);

  const decide = (action: () => Promise<unknown>, done: string) =>
    run(async () => {
      setMessage('');
      try {
        await action();
      } finally {
        // 다른 관리자가 먼저 처리해서 실패했을 때도 목록을 새로 읽는다
        void load();
        void onChange();
      }
      setRejecting(null);
      setMessage(done);
    });

  return (
    <main className="list-page">
      <h1>예약 승인</h1>
      <p className="sub">시작이 가까운 신청부터 보여줍니다. 시작 시각까지 처리하지 않은 신청은 자동으로 취소됩니다.</p>
      {message && <p role="status" className="notice">{message}</p>}
      {(loadError || (error && !list?.some((r) => r.id === rejecting))) && <p role="alert" className="alert">{loadError || error}</p>}
      {list && (
        <ul className="rows">
          {list.map((r) => (
            <li key={r.id}>
              <div className="row">
                <div className="day">
                  <strong><DayText date={r.date} /></strong>
                  <div className="muted">{r.startTime}~{r.endTime}</div>
                  {r.date === now.date && <span className="tag yellow">오늘 {r.startTime}까지 처리</span>}
                </div>
                <div className="body">
                  <strong>{r.title}</strong>
                  <div>{r.placeName}</div>
                  <div className="muted">신청한 사람: {r.memberName}</div>
                  {r.description && <div className="muted small">{r.description}</div>}
                </div>
                {rejecting !== r.id && (
                  <div className="actions">
                    <button className="btn dan" disabled={busy} onClick={() => { setRejecting(r.id); setError(''); setMessage(''); }}>거절</button>
                    <button className="btn pri" disabled={busy}
                      onClick={() => { setRejecting(null); void decide(() => api.approveReservation(r.id), `${r.memberName} 님의 ${r.title} 신청을 승인했습니다.`); }}>승인</button>
                  </div>
                )}
              </div>
              {rejecting === r.id && (
                <div className="panel">
                  <ReasonForm label="거절 사유" submitText="신청 거절" busy={busy} error={error}
                    onBack={() => { setRejecting(null); setError(''); }}
                    onSubmit={(reason) => void decide(() => api.rejectReservation(r.id, reason), `${r.memberName} 님의 ${r.title} 신청을 거절했습니다.`)} />
                </div>
              )}
            </li>
          ))}
          {!list.length && (
            <li className="empty">
              <strong>기다리는 신청이 없습니다</strong>
              <div className="muted">승인이 필요한 회의실에 신청이 들어오면 여기에 나타납니다.</div>
            </li>
          )}
        </ul>
      )}
      <p className="muted">이미 확정된 예약은 <a href="#/">시간표</a>에서 예약을 눌러 취소할 수 있습니다.</p>
    </main>
  );
}
