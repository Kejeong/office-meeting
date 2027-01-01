import type { AdminReservation, Amenity, Member, MemberStatus, Place, Reservation, TimetableItem } from './types';

const TOKEN_KEY = 'accessToken';

export class ApiError extends Error {
  constructor(
    readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

export const token = {
  exists: () => sessionStorage.getItem(TOKEN_KEY) !== null,
  save: (value: string) => sessionStorage.setItem(TOKEN_KEY, value),
  clear: () => sessionStorage.removeItem(TOKEN_KEY),
};

/** 로그인이 풀렸거나 권한이 바뀐 것을 App에 알린다. */
export const authEvents = {
  onLoginRequired: () => {},
  onAccessDenied: () => {},
};

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  const accessToken = sessionStorage.getItem(TOKEN_KEY);
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const response = await fetch(path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  }).catch(() => null);

  if (response?.status === 204) return undefined as T;
  const data = await response?.json().catch(() => null);
  if (response?.ok && data !== null) return data as T;
  if (!data?.code) {
    throw new ApiError('NO_RESPONSE', '서버에 연결할 수 없습니다. API 서버가 켜져 있는지 확인해 주세요.');
  }

  // 로그인 실패(LOGIN_FAILED)도 401이므로 상태가 아니라 code로 구분한다.
  // 기다리는 사이 다시 로그인했다면 이전 토큰의 응답으로 로그아웃시키지 않는다
  if (data.code === 'LOGIN_REQUIRED' && accessToken === sessionStorage.getItem(TOKEN_KEY)) {
    authEvents.onLoginRequired();
  }
  if (data.code === 'ACCESS_DENIED') authEvents.onAccessDenied();
  const fieldErrors = Object.values((data.errors ?? {}) as Record<string, string>);
  throw new ApiError(data.code, fieldErrors[0] ?? data.detail);
}

const get = <T>(path: string) => request<T>('GET', path);
const post = <T>(path: string, body?: unknown) => request<T>('POST', path, body);
const put = <T>(path: string, body: unknown) => request<T>('PUT', path, body);

export interface PlaceFilter {
  building: string;
  minCapacity: string;
  amenities: Amenity[];
}

export interface BookingInput {
  placeId: string;
  date: string;
  startTime: string;
  endTime: string;
  title: string;
  description: string;
}

export const api = {
  signUp: (email: string, password: string, name: string) => post<Member>('/api/members', { email, password, name }),
  login: (email: string, password: string) => post<{ accessToken: string }>('/api/auth/login', { email, password }),
  me: () => get<Member>('/api/members/me'),
  changePassword: (currentPassword: string, newPassword: string) =>
    put<void>('/api/members/me/password', { currentPassword, newPassword }),

  places: (filter?: PlaceFilter) => {
    const query = new URLSearchParams();
    if (filter?.building) query.set('building', filter.building);
    if (filter?.minCapacity) query.set('minCapacity', filter.minCapacity);
    if (filter?.amenities.length) query.set('amenities', filter.amenities.join(','));
    return get<Place[]>(`/api/places?${query}`);
  },
  timetable: (placeId: string, date: string) =>
    get<TimetableItem[]>(`/api/places/${encodeURIComponent(placeId)}/reservations?date=${date}`),

  book: (input: BookingInput) => post<Reservation>('/api/reservations', input),
  myReservations: () => get<Reservation[]>('/api/reservations/me'),
  editReservation: (id: number, title: string, description: string) =>
    put<Reservation>(`/api/reservations/${id}`, { title, description }),
  cancelReservation: (id: number) => post<Reservation>(`/api/reservations/${id}/cancel`),

  pendingReservations: () => get<AdminReservation[]>('/api/admin/reservations'),
  approveReservation: (id: number) => post<AdminReservation>(`/api/admin/reservations/${id}/approve`),
  rejectReservation: (id: number, reason: string) =>
    post<AdminReservation>(`/api/admin/reservations/${id}/reject`, { reason }),
  cancelByAdmin: (id: number, reason: string) =>
    post<AdminReservation>(`/api/admin/reservations/${id}/cancel`, { reason }),

  members: (status: MemberStatus) => get<Member[]>(`/api/admin/members?status=${status}`),
  approveMember: (id: number) => post<Member>(`/api/admin/members/${id}/approve`),
  rejectMember: (id: number) => post<Member>(`/api/admin/members/${id}/reject`),
  grantAdmin: (id: number) => post<Member>(`/api/admin/members/${id}/grant-admin`),
  revokeAdmin: (id: number) => post<Member>(`/api/admin/members/${id}/revoke-admin`),
  deactivate: (id: number) => post<Member>(`/api/admin/members/${id}/deactivate`),
  issueTemporaryPassword: (id: number) =>
    post<{ temporaryPassword: string }>(`/api/admin/members/${id}/temporary-password`),
};
