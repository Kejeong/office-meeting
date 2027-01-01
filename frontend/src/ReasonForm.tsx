import { useState } from 'react';

interface Props {
  label: string;
  submitText: string;
  busy: boolean;
  error: string;
  onSubmit: (reason: string) => void;
  onBack: () => void;
}

/** 거절이나 취소 사유. 비어 있으면 서버가 돌려준 오류를 error로 보여준다. */
export function ReasonForm({ label, submitText, busy, error, onSubmit, onBack }: Props) {
  const [reason, setReason] = useState('');
  return (
    <form
      className="reason"
      onSubmit={(e) => {
        e.preventDefault();
        onSubmit(reason.trim());
      }}
    >
      <label className="lab" htmlFor="reason">{label}</label>
      <textarea className="in" id="reason" rows={3} maxLength={500} autoFocus value={reason}
        onChange={(e) => setReason(e.target.value)} placeholder="신청한 사람이 내 예약에서 이 사유를 봅니다" />
      {error && <div role="alert" className="field-error">{error}</div>}
      <div className="actions">
        <button type="button" className="btn" onClick={onBack}>돌아가기</button>
        <button className="btn danf" disabled={busy}>{submitText}</button>
      </div>
    </form>
  );
}
