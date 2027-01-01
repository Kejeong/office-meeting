import { useCallback, useEffect, useState, useSyncExternalStore } from 'react';

import { api, authEvents, token } from './api';
import { Header } from './Header';
import { Approvals } from './pages/Approvals';
import { Board } from './pages/Board';
import { Login } from './pages/Login';
import { Members } from './pages/Members';
import { MyReservations } from './pages/MyReservations';
import { Password } from './pages/Password';
import type { Member } from './types';

export interface PendingCounts {
  reservations: number;
  members: number;
}

const subscribeHash = (onChange: () => void) => {
  window.addEventListener('hashchange', onChange);
  return () => window.removeEventListener('hashchange', onChange);
};

export function App() {
  const path = useSyncExternalStore(subscribeHash, () => location.hash.slice(1));
  const [me, setMe] = useState<Member | null>(null);
  const [checking, setChecking] = useState(token.exists);
  const [loginNotice, setLoginNotice] = useState('');
  const [loadError, setLoadError] = useState('');
  const [counts, setCounts] = useState<PendingCounts>({ reservations: 0, members: 0 });

  const leave = useCallback((notice: string) => {
    token.clear();
    location.hash = '';
    setMe(null);
    setChecking(false);
    setLoginNotice(notice);
  }, []);

  const loadMe = useCallback(async () => {
    setLoadError('');
    try {
      setMe(await api.me());
    } catch (e) {
      setLoadError((e as Error).message);
    } finally {
      setChecking(false);
    }
  }, []);

  useEffect(() => {
    authEvents.onLoginRequired = () => leave('로그인이 만료되었습니다. 다시 로그인해 주세요.');
    authEvents.onAccessDenied = () => void loadMe();
    if (token.exists()) void loadMe();
  }, [leave, loadMe]);

  const admin = me?.role === 'ADMIN';
  const refreshCounts = useCallback(async () => {
    if (!admin) return;
    try {
      const [reservations, members] = await Promise.all([api.pendingReservations(), api.members('PENDING')]);
      setCounts({ reservations: reservations.length, members: members.length });
    } catch {
      // 메뉴의 숫자일 뿐이라 그대로 둔다. 연결 문제는 화면 본문이 알린다
    }
  }, [admin]);

  useEffect(() => {
    void refreshCounts();
    const timer = setInterval(() => void refreshCounts(), 60_000);
    return () => clearInterval(timer);
  }, [refreshCounts, path]);

  if (checking) return null;
  if (!me && loadError && token.exists()) {
    return (
      <div className="app">
        <main className="narrow">
          <p role="alert" className="alert">{loadError}</p>
          <button className="btn" onClick={() => void loadMe()}>다시 시도</button>
        </main>
      </div>
    );
  }
  if (!me) {
    return (
      <Login
        notice={loginNotice}
        onLogin={async (accessToken) => {
          token.save(accessToken);
          await loadMe();
          setLoginNotice('');
        }}
      />
    );
  }

  return (
    <div className="app">
      <Header me={me} path={path} counts={counts} onLogout={() => leave('')} />
      {path === '/my' ? (
        <MyReservations />
      ) : path === '/password' ? (
        <Password />
      ) : admin && path === '/approvals' ? (
        <Approvals onChange={refreshCounts} />
      ) : admin && path === '/members' ? (
        <Members me={me} pendingCount={counts.members} onChange={refreshCounts} onMeChange={loadMe} />
      ) : (
        <Board admin={admin} onChange={refreshCounts} />
      )}
    </div>
  );
}
