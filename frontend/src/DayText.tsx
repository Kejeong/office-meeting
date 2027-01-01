import { dayClass, holidayName } from './holidays';
import { dayText } from './time';

/** 날짜를 쓰고 주말과 공휴일을 색으로 구분한다. 색만으로 알기 어려운 공휴일은 이름도 붙인다. */
export function DayText({ date }: { date: string }) {
  const holiday = holidayName(date);
  return <span className={dayClass(date)}>{dayText(date)}{holiday && ` (${holiday})`}</span>;
}
