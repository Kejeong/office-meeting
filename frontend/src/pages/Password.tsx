import { useState, type FormEvent } from 'react';

import { api } from '../api';
import { useAction } from '../useAction';

export function Password() {
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [confirm, setConfirm] = useState('');
  const [done, setDone] = useState(false);
  const { busy, error, setError, run } = useAction();

  function submit(e: FormEvent) {
    e.preventDefault();
    setDone(false);
    if (!current) return setError('지금 비밀번호를 입력해 주세요.');
    if (next.length < 8) return setError('비밀번호는 8자 이상이어야 합니다.');
    if (next !== confirm) return setError('새 비밀번호가 서로 다릅니다.');
    void run(async () => {
      await api.changePassword(current, next);
      setCurrent('');
      setNext('');
      setConfirm('');
      setDone(true);
    });
  }

  return (
    <main className="narrow">
      <h1>비밀번호 변경</h1>
      <p className="sub">임시 비밀번호로 로그인했다면 지금 새 비밀번호로 바꿔 주세요.</p>
      <form className="card" onSubmit={submit} noValidate>
        {error && <div role="alert" className="alert">{error}</div>}
        {done && <p role="status" className="notice">비밀번호를 변경했습니다.</p>}
        <div>
          <label className="lab" htmlFor="current">지금 비밀번호</label>
          <input className="in" id="current" type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} />
        </div>
        <div>
          <label className="lab" htmlFor="next">새 비밀번호</label>
          <input className="in" id="next" type="password" autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} />
          <div className="help">8자 이상 입력해 주세요.</div>
        </div>
        <div>
          <label className="lab" htmlFor="confirm">새 비밀번호 확인</label>
          <input className="in" id="confirm" type="password" autoComplete="new-password" value={confirm} onChange={(e) => setConfirm(e.target.value)} />
        </div>
        <button className="btn pri tall" disabled={busy}>비밀번호 변경</button>
      </form>
    </main>
  );
}
