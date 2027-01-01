import { useEffect, useState } from 'react';

/** 날짜는 "2027-01-04", 시각은 0시부터 센 분으로 다룬다. API의 "24:00"은 1440이다. */
export interface Now {
  date: string;
  minute: number;
}

const seoulClock = new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Asia/Seoul',
  dateStyle: 'short',
  timeStyle: 'short',
});

/** 보는 사람의 컴퓨터 시간대와 상관없이 회사(서울) 시각을 쓴다. */
function currentTime(): Now {
  const [date, time] = seoulClock.format(new Date()).split(' ');
  return { date, minute: toMinute(time) };
}

export function useNow(): Now {
  const [now, setNow] = useState(currentTime);
  useEffect(() => {
    const timer = setInterval(() => {
      const next = currentTime();
      setNow((prev) => (prev.date === next.date && prev.minute === next.minute ? prev : next));
    }, 5000);
    return () => clearInterval(timer);
  }, []);
  return now;
}

/** 서버의 ReservationRules.hasPassed와 같은 기준이다. */
export function hasPassed(date: string, minute: number, now: Now): boolean {
  return date < now.date || (date === now.date && minute <= now.minute);
}

export function toMinute(time: string): number {
  const [hour, minute] = time.split(':').map(Number);
  return hour * 60 + minute;
}

export function toTime(minute: number): string {
  return `${String(Math.floor(minute / 60)).padStart(2, '0')}:${String(minute % 60).padStart(2, '0')}`;
}

export function addDays(date: string, days: number): string {
  const day = new Date(`${date}T00:00:00Z`);
  day.setUTCDate(day.getUTCDate() + days);
  return day.toISOString().slice(0, 10);
}

/** 올해가 아니면 연도를 붙인다. */
function yearText(year: number): string {
  return String(year) === currentTime().date.slice(0, 4) ? '' : `${year}년 `;
}

/** 1월 4일 월요일 */
export function dayText(date: string): string {
  const day = new Date(`${date}T00:00:00Z`);
  return `${yearText(day.getUTCFullYear())}${day.getUTCMonth() + 1}월 ${day.getUTCDate()}일 ${'일월화수목금토'[day.getUTCDay()]}요일`;
}

/** 1월 4일 14:00~15:00 */
export function whenText(r: { date: string; startTime: string; endTime: string }): string {
  const [year, month, day] = r.date.split('-').map(Number);
  return `${yearText(year)}${month}월 ${day}일 ${r.startTime}~${r.endTime}`;
}

export function durationText(minutes: number): string {
  const hours = Math.floor(minutes / 60);
  return [hours && `${hours}시간`, minutes % 60 && `${minutes % 60}분`].filter(Boolean).join(' ');
}
