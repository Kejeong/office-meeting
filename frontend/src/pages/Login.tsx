import { useState, type FormEvent } from 'react';

import { api } from '../api';
import { useAction } from '../useAction';

interface Props {
  notice: string;
  onLogin: (accessToken: string) => Promise<void>;
}

export function Login({ notice, onLogin }: Props) {
  const [view, setView] = useState<'login' | 'join' | 'done'>('login');
  return (
    <div className="app login">
      <main>
        <div>
          {view === 'login' && <LoginForm notice={notice} onLogin={onLogin} onJoin={() => setView('join')} />}
          {view === 'join' && <JoinForm onDone={() => setView('done')} onBack={() => setView('login')} />}
          {view === 'done' && (
            <>
              <h1>가입을 신청했습니다</h1>
              <p role="status">관리자가 확인하고 승인하면 로그인할 수 있습니다. 알림은 따로 가지 않으니 잠시 후 로그인해 보세요.</p>
              <button className="btn pri" onClick={() => setView('login')}>로그인으로 돌아가기</button>
            </>
          )}
        </div>
      </main>
      <Art />
    </div>
  );
}

function LoginForm({ notice, onLogin, onJoin }: Props & { onJoin: () => void }) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const { busy, error, setError, run } = useAction();

  function submit(e: FormEvent) {
    e.preventDefault();
    if (!email.trim() || !password) return setError('이메일과 비밀번호를 입력해 주세요.');
    void run(async () => onLogin((await api.login(email.trim(), password)).accessToken));
  }

  return (
    <>
      <h1 className="big">회의실 예약</h1>
      {(error || notice) && <div role="alert" className="alert">{error || notice}</div>}
      <form onSubmit={submit} noValidate>
        <div>
          <label className="lab" htmlFor="email">회사 이메일</label>
          <input className="in" id="email" type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} />
        </div>
        <div>
          <label className="lab" htmlFor="password">비밀번호</label>
          <input className="in" id="password" type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
          <div className="help">비밀번호를 잊었다면 관리자에게 임시 비밀번호를 요청해 주세요.</div>
        </div>
        <button className="btn pri tall" disabled={busy}>로그인</button>
      </form>
      <div className="join">
        <span>처음 사용하시나요?</span>
        <button className="btn" onClick={onJoin}>가입 신청</button>
      </div>
    </>
  );
}

function JoinForm({ onDone, onBack }: { onDone: () => void; onBack: () => void }) {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const { busy, error, setError, run } = useAction();

  function submit(e: FormEvent) {
    e.preventDefault();
    if (!name.trim()) return setError('이름을 입력해 주세요.');
    if (!email.trim()) return setError('회사 이메일을 입력해 주세요.');
    if (password.length < 8) return setError('비밀번호는 8자 이상이어야 합니다.');
    void run(async () => {
      await api.signUp(email.trim(), password, name.trim());
      onDone();
    });
  }

  return (
    <>
      <div>
        <h1>가입 신청</h1>
        <p className="sub">관리자가 승인하면 로그인할 수 있습니다.</p>
      </div>
      {error && <div role="alert" className="alert">{error}</div>}
      <form onSubmit={submit} noValidate>
        <div>
          <label className="lab" htmlFor="join-name">이름</label>
          <input className="in" id="join-name" autoComplete="name" maxLength={50} value={name} onChange={(e) => setName(e.target.value)} />
        </div>
        <div>
          <label className="lab" htmlFor="join-email">회사 이메일</label>
          <input className="in" id="join-email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} />
          <div className="help">@officemeeting.example 주소만 사용할 수 있습니다.</div>
        </div>
        <div>
          <label className="lab" htmlFor="join-password">비밀번호</label>
          <input className="in" id="join-password" type="password" autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} />
          <div className="help">8자 이상 입력해 주세요.</div>
        </div>
        <button className="btn pri tall" disabled={busy}>가입 신청</button>
      </form>
      <button className="btn" onClick={onBack}>로그인으로 돌아가기</button>
    </>
  );
}

/** 시간표를 본뜬 장식. [왼쪽 위치, 너비, 색] */
const ART: [number, number, string][][] = [
  [[4, 17, 'a'], [30, 12, 'b'], [58, 30, 'a']],
  [[0, 10, 'b'], [18, 36, 'a'], [66, 18, 'wait']],
  [[10, 22, 'b'], [44, 24, 'pick']],
  [[0, 30, 'a'], [40, 14, 'b'], [62, 38, 'b']],
  [[16, 12, 'a'], [34, 30, 'b'], [72, 16, 'a']],
];

function Art() {
  return (
    <div className="art" aria-hidden="true">
      {ART.map((row, i) => (
        <div key={i}>
          {row.map(([left, width, color]) => (
            <span key={left} className={color} style={{ left: `${left}%`, width: `${width}%` }} />
          ))}
        </div>
      ))}
    </div>
  );
}
