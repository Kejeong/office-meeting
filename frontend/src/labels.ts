import type { Amenity, ReservationStatus } from './types';

export const AMENITY: Record<Amenity, string> = {
  MONITOR: '모니터',
  PROJECTOR: '프로젝터',
  WHITEBOARD: '화이트보드',
  VIDEO_CONF: '화상회의',
  MICROPHONE: '마이크',
};

/** [이름, 색을 정하는 class] */
export const STATUS: Record<ReservationStatus, [string, string]> = {
  CONFIRMED: ['확정', 'blue'],
  PENDING: ['승인 대기', 'yellow'],
  REJECTED: ['거절', 'red'],
  CANCELLED: ['취소함', 'gray'],
  CANCELLED_BY_ADMIN: ['관리자 취소', 'red'],
  AUTO_CANCELLED: ['자동 취소', 'gray'],
};
