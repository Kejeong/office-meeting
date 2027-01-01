import { useEffect, useState } from 'react';

import { api } from '../api';
import type { Member, MemberStatus } from '../types';
import { useAction } from '../useAction';

const TABS: { status: MemberStatus; name: string; help: string; empty: string }[] = [
  { status: 'APPROVED', name: '사용 중', help: '관리자 지정과 해제, 임시 비밀번호 발급, 퇴사자 비활성화를 합니다.', empty: '' },
  { status: 'PENDING', name: '가입 대기', help: '이메일 인증이 없으므로, 우리 회사 구성원이 맞는지 확인하고 승인해 주세요.', empty: '기다리는 가입 신청이 없습니다.' },
  { status: 'REJECTED', name: '거절됨', help: '거절된 사람은 같은 이메일로 다시 가입을 신청할 수 있습니다.', empty: '거절한 가입이 없습니다.' },
  { status: 'DEACTIVATED', name: '비활성', help: '비활성화한 계정은 로그인할 수 없고, 다시 되살릴 수 없습니다.', empty: '비활성화한 계정이 없습니다.' },
];

type Ask = 'role' | 'temporary' | 'deactivate';

interface Props {
  me: Member;
  pendingCount: number;
  onChange: () => Promise<void>;
  onMeChange: () => Promise<void>;
}

export function Members({ me, pendingCount, onChange, onMeChange }: Props) {
  const [tab, setTab] = useState(TABS[0]);
  const [list, setList] = useState<{ status: MemberStatus; members: Member[] } | null>(null);
  const [ask, setAsk] = useState<{ kind: Ask; member: Member } | null>(null);
  const [issued, setIssued] = useState<{ member: Member; password: string } | null>(null);
  const [message, setMessage] = useState('');
  const [loadError, setLoadError] = useState('');
  const { busy, error, setError, run } = useAction();
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let current = true;
    api.members(tab.status).then(
      (members) => {
        if (!current) return;
        setList({ status: tab.status, members });
        setLoadError('');
      },
      (e: Error) => current && setLoadError(e.message),
    );
    return () => { current = false; };
  }, [tab, version]);

  function reset() {
    setAsk(null);
    setIssued(null);
    setMessage('');
    setError('');
  }

  const act = (action: () => Promise<unknown>, done: string, member: Member) =>
    run(async () => {
      setMessage('');
      try {
        await action();
      } finally {
        // 다른 관리자가 먼저 처리해서 실패했을 때도 목록을 새로 읽는다
        setVersion((v) => v + 1);
        void onChange();
      }
      setAsk(null);
      setMessage(done);
      // 자기 권한을 바꿨다면 메뉴도 바로 바뀌어야 한다
      if (member.id === me.id) await onMeChange();
    });

  const issue = (member: Member) =>
    run(async () => {
      const { temporaryPassword } = await api.issueTemporaryPassword(member.id);
      setAsk(null);
      setIssued({ member, password: temporaryPassword });
    });

  const rows = list?.status === tab.status ? list.members : null;
  // 임시 비밀번호는 다시 볼 수 없으므로, 닫기를 누르기 전에는 다른 처리를 막는다
  const locked = busy || issued !== null;
  const lastAdmin = tab.status === 'APPROVED' && rows?.filter((m) => m.role === 'ADMIN').length === 1;

  return (
    <main className="members">
      <h1>구성원 관리</h1>
      <div role="group" aria-label="구성원 상태" className="tabs">
        {TABS.map((t) => (
          <button key={t.status} className={t === tab ? 'btn chosen' : 'btn'} aria-pressed={t === tab} disabled={issued !== null}
            onClick={() => { reset(); setTab(t); }}>{t.name}{t.status === 'PENDING' && pendingCount > 0 && ` ${pendingCount}`}</button>
        ))}
      </div>
      <p className="sub">{tab.help}{lastAdmin && ' 마지막 관리자는 해제하거나 비활성화할 수 없습니다.'}</p>
      {message && <p role="status" className="notice">{message}</p>}
      {(loadError || (error && !ask)) && <p role="alert" className="alert">{loadError || error}</p>}
      <div className="columns">
        <div className="table-box">
          <table>
            <thead><tr><th scope="col">이름</th><th scope="col">이메일</th><th scope="col">권한</th><th scope="col">처리</th></tr></thead>
            <tbody>
              {rows?.map((m) => {
                const last = lastAdmin && m.role === 'ADMIN';
                const open = (kind: Ask) => () => { reset(); setAsk({ kind, member: m }); };
                return (
                  <tr key={m.id}>
                    <th scope="row">{m.name}</th>
                    <td>{m.email}</td>
                    <td>{m.role === 'ADMIN' ? '관리자' : '구성원'}</td>
                    <td>
                      <div className="actions">
                        {m.status === 'PENDING' && (
                          <>
                            <button className="btn dan" disabled={busy} onClick={() => void act(() => api.rejectMember(m.id), `${m.name} 님의 가입을 거절했습니다.`, m)}>거절</button>
                            <button className="btn pri" disabled={busy} onClick={() => void act(() => api.approveMember(m.id), `${m.name} 님의 가입을 승인했습니다.`, m)}>승인</button>
                          </>
                        )}
                        {m.status === 'APPROVED' && (
                          <>
                            <button className="btn" disabled={locked || last} onClick={open('role')}>{m.role === 'ADMIN' ? '관리자 해제' : '관리자 지정'}</button>
                            <button className="btn" disabled={locked} onClick={open('temporary')}>임시 비밀번호</button>
                            <button className="btn dan" disabled={locked || last} onClick={open('deactivate')}>비활성화</button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
          {rows?.length === 0 && <div className="empty">{tab.empty}</div>}
        </div>
        {ask && <Confirm kind={ask.kind} member={ask.member} busy={busy} error={error} onBack={reset} act={act} issue={issue} />}
        {issued && (
          <aside aria-label="임시 비밀번호" aria-live="polite">
            <h2>{issued.member.name} 님의 임시 비밀번호</h2>
            <p>이 창을 닫으면 다시 볼 수 없습니다. 본인에게 직접 전달하고, 로그인한 뒤 바꾸도록 안내해 주세요.</p>
            <div className="secret">{issued.password}</div>
            <button className="btn" onClick={reset}>닫기</button>
          </aside>
        )}
      </div>
    </main>
  );
}

interface ConfirmProps {
  kind: Ask;
  member: Member;
  busy: boolean;
  error: string;
  onBack: () => void;
  act: (action: () => Promise<unknown>, done: string, member: Member) => Promise<void>;
  issue: (member: Member) => Promise<void>;
}

function Confirm({ kind, member, busy, error, onBack, act, issue }: ConfirmProps) {
  const n = `${member.name} 님`;
  const c =
    kind === 'temporary' ? {
      head: `${n}에게 임시 비밀번호를 발급할까요?`, text: '지금 비밀번호로는 더 이상 로그인할 수 없습니다.',
      button: '발급', style: 'pri', go: () => issue(member),
    } : kind === 'deactivate' ? {
      head: `${n} 계정을 비활성화할까요?`, text: '아직 시작하지 않은 예약과 신청이 모두 자동으로 취소됩니다. 비활성화한 계정은 되살릴 수 없습니다.',
      button: '비활성화', style: 'danf', go: () => act(() => api.deactivate(member.id), `${n} 계정을 비활성화했습니다.`, member),
    } : member.role === 'ADMIN' ? {
      head: `${n}의 관리자 권한을 해제할까요?`, text: '해제하면 바로 예약 승인과 구성원 관리를 할 수 없게 됩니다.',
      button: '관리자 해제', style: 'danf', go: () => act(() => api.revokeAdmin(member.id), `${n}의 관리자 권한을 해제했습니다.`, member),
    } : {
      head: `${n}을 관리자로 지정할까요?`, text: '모든 회의실의 예약 승인과 취소, 구성원 관리를 할 수 있게 됩니다.',
      button: '관리자 지정', style: 'pri', go: () => act(() => api.grantAdmin(member.id), `${n}을 관리자로 지정했습니다.`, member),
    };
  return (
    <aside aria-label="확인" aria-live="polite">
      <h2>{c.head}</h2>
      <p>{c.text}</p>
      {error && <div role="alert" className="alert">{error}</div>}
      <div className="two">
        <button className="btn" onClick={onBack}>돌아가기</button>
        <button className={`btn ${c.style}`} disabled={busy} onClick={() => void c.go()}>{c.button}</button>
      </div>
    </aside>
  );
}
