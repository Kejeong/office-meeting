import type { ReactNode } from 'react';

import type { PendingCounts } from './App';
import type { Member } from './types';

interface Props {
  me: Member;
  path: string;
  counts: PendingCounts;
  onLogout: () => void;
}

export function Header({ me, path, counts, onLogout }: Props) {
  const admin = me.role === 'ADMIN';
  const link = (to: string, children: ReactNode, label?: string) => {
    const on = path === to || (to === '/' && path === '');
    return (
      <a className={on ? 'nav on' : 'nav'} href={`#${to}`} aria-current={on ? 'page' : undefined} aria-label={label}>
        {children}
      </a>
    );
  };

  return (
    <header className="top">
      <div>
        <div className="logo">
          <svg width="22" height="22" viewBox="0 0 22 22" aria-hidden="true">
            <rect x="1" y="2" width="20" height="18" rx="2" fill="#0B72BF" />
            <rect x="4" y="6" width="7" height="3" fill="#fff" />
            <rect x="9" y="12" width="9" height="3" fill="#FFCF66" />
          </svg>
          회의실 예약
        </div>
        <nav aria-label="주 메뉴">
          {link('/', '예약하기')}
          {link('/my', '내 예약')}
          {admin && link('/approvals', <>예약 승인<Count value={counts.reservations} /></>)}
          {admin && link('/members', <>구성원 관리<Count value={counts.members} /></>)}
        </nav>
        <div className="account">
          {link('/password', admin && me.name !== '관리자' ? `${me.name} 관리자` : me.name, `${me.name}, 비밀번호 변경`)}
          <button className="nav" onClick={onLogout}>로그아웃</button>
        </div>
      </div>
    </header>
  );
}

function Count({ value }: { value: number }) {
  return value > 0 ? <span className="count">{value}</span> : null;
}
