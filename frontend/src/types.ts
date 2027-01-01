export type Role = 'MEMBER' | 'ADMIN';
export type MemberStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'DEACTIVATED';

export interface Member {
  id: number;
  email: string;
  name: string;
  role: Role;
  status: MemberStatus;
}

export type Amenity = 'MONITOR' | 'PROJECTOR' | 'WHITEBOARD' | 'VIDEO_CONF' | 'MICROPHONE';

export interface Place {
  id: string;
  name: string;
  building: string;
  floor: number;
  capacity: number;
  amenities: Amenity[];
  operatingHours: { start: string; end: string };
  maxBookingMinutes: number | null;
  requiresApproval: boolean;
  status: 'ACTIVE' | 'MAINTENANCE';
  note: string | null;
}

export type ReservationStatus =
  | 'PENDING'
  | 'CONFIRMED'
  | 'REJECTED'
  | 'AUTO_CANCELLED'
  | 'CANCELLED'
  | 'CANCELLED_BY_ADMIN';

export interface Reservation {
  id: number;
  placeId: string;
  placeName: string;
  date: string;
  startTime: string;
  endTime: string;
  title: string;
  description: string | null;
  status: ReservationStatus;
  reason: string | null;
}

export interface AdminReservation extends Reservation {
  memberName: string;
}

/** 다른 사람의 예약이면 id와 title이 null이다. 관리자에게는 모두 보인다. */
export interface TimetableItem {
  id: number | null;
  memberName: string;
  startTime: string;
  endTime: string;
  status: ReservationStatus;
  title: string | null;
}
