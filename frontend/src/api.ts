export interface User {
  id: string
  email: string
  displayName: string
}

export interface Credentials {
  email: string
  password: string
}

export interface TripFields {
  title: string
  city: string
  timeZone: string
  startDate: string
  endDate: string
}

export interface Trip extends TripFields {
  id: string
}

type TripRole = 'ORGANIZER' | 'PARTICIPANT'

export interface Membership {
  trip: Trip
  role: TripRole
}

export interface TripMember {
  userId: string
  displayName: string
  role: TripRole
}

export type InvitationPreview = Pick<TripFields, 'title' | 'city' | 'startDate' | 'endDate'>

export interface CreatedInvitation {
  id: string
  token: string
  expiresAt: string
}

export type EventStatus = 'UPCOMING' | 'STARTED' | 'COMPLETED' | 'CANCELLED'

export interface EventLocation {
  latitude: number
  longitude: number
}

export interface EventInformation {
  title: string
  venue: string
  startsAt: string
  timeZone: string
  description: string | null
  url: string | null
  estimatedCost: number | null
  currency: string | null
}

export interface EventFields extends EventInformation {
  latitude: number | null
  longitude: number | null
}

export interface EventSummary extends Pick<EventFields, 'title' | 'venue' | 'startsAt' | 'timeZone'> {
  id: string
  organizerId: string
  status: EventStatus
}

export interface SingleEvent extends EventFields, EventSummary {
  memberCount: number
  members: { userId: string; displayName: string }[]
}

type EventInvitationPreview = EventInformation & { status: EventStatus; expiresAt: string }
type ActiveEventInvitation = Pick<CreatedInvitation, 'id' | 'expiresAt'>

export interface IdeaFields {
  title: string
  description: string
  estimatedCost: number | null
  currency: string | null
  url: string | null
}

export interface Idea extends IdeaFields {
  id: string
  authorId: string
  authorDisplayName: string
  createdAt: string
  voteCount: number
  votedByMe: boolean
  scheduled: boolean
}

export interface IdeaComment {
  id: string
  text: string
  authorId: string
  authorDisplayName: string
  createdAt: string
}

interface ScheduleTimes {
  startsAt: string
  endsAt: string
}

export interface ScheduleFields extends ScheduleTimes {
  ideaId: string
}

export interface ScheduleItem extends ScheduleFields {
  id: string
  ideaTitle: string
}

interface CsrfToken {
  headerName: string
  token: string
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PATCH' | 'DELETE'
  body?: object
  csrf?: boolean
  signal?: AbortSignal
}

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    message: string,
  ) {
    super(message)
  }
}

export function isUnauthorized(error: unknown) {
  return error instanceof ApiError && error.status === 401
}

export function errorMessage(error: unknown) {
  return error instanceof ApiError
    ? error.message
    : 'Не удалось выполнить запрос. Попробуйте ещё раз.'
}

async function request(path: string, options: RequestOptions = {}) {
  const headers = new Headers({ Accept: 'application/json' })
  if (options.body) headers.set('Content-Type', 'application/json')

  if (options.csrf) {
    const token = await readJson<CsrfToken>('/auth/csrf')
    headers.set(token.headerName, token.token)
  }

  let response: Response
  try {
    response = await fetch('/api/v1' + path, {
      method: options.method ?? 'GET',
      credentials: 'same-origin',
      cache: 'no-store',
      headers,
      body: options.body ? JSON.stringify(options.body) : undefined,
      signal: options.signal,
    })
  } catch (error) {
    if (options.signal?.aborted) throw error
    throw new ApiError(0, 'Не удалось связаться с сервером. Попробуйте ещё раз.')
  }

  if (response.ok) return response

  const problem = await response.json().catch(() => null) as {
    detail?: unknown
    errors?: unknown
  } | null
  const errors = Array.isArray(problem?.errors)
    ? problem.errors.filter((item): item is string => typeof item === 'string')
    : []
  const fallback = response.status === 401
    ? 'Войдите в аккаунт, чтобы продолжить.'
    : 'Не удалось выполнить запрос. Попробуйте ещё раз.'
  const message = errors.length
    ? errors.join(' · ')
    : typeof problem?.detail === 'string' ? problem.detail : fallback

  throw new ApiError(response.status, message)
}

async function readJson<T>(path: string, options?: RequestOptions): Promise<T> {
  const response = await request(path, options)
  return await response.json() as Promise<T>
}

function tripIdeasEndpoint(tripId: string) {
  return '/trips/' + encodeURIComponent(tripId) + '/ideas'
}

function ideaEndpoint(tripId: string, ideaId: string) {
  return tripIdeasEndpoint(tripId) + '/' + encodeURIComponent(ideaId)
}

function ideaCommentsEndpoint(tripId: string, ideaId: string) {
  return ideaEndpoint(tripId, ideaId) + '/comments'
}

function scheduleEndpoint(tripId: string) {
  return '/trips/' + encodeURIComponent(tripId) + '/schedule'
}

function eventEndpoint(eventId: string) {
  return '/events/' + encodeURIComponent(eventId)
}

function eventInvitationEndpoint(token: string) {
  return '/event-invitations/' + encodeURIComponent(token)
}

export const api = {
  getCurrentUser: (signal?: AbortSignal) => readJson<User>('/users/me', { signal }),

  async register(details: Credentials & { displayName: string }) {
    await request('/auth/register', { method: 'POST', body: details })
  },

  async login(credentials: Credentials) {
    await request('/auth/login', { method: 'POST', body: credentials, csrf: true })
  },

  async logout() {
    await request('/auth/logout', { method: 'POST', csrf: true })
  },

  myTrips: (signal: AbortSignal) => readJson<Membership[]>('/users/me/trips', { signal }),

  trip: (id: string, signal: AbortSignal) =>
    readJson<Trip>('/trips/' + encodeURIComponent(id), { signal }),

  tripMembers: (tripId: string, signal: AbortSignal) =>
    readJson<TripMember[]>('/trips/' + encodeURIComponent(tripId) + '/members', { signal }),

  async transferTripOrganizer(tripId: string, userId: string) {
    await request('/trips/' + encodeURIComponent(tripId) + '/organizer/transfer', {
      method: 'POST',
      body: { userId },
      csrf: true,
    })
  },

  async leaveTrip(tripId: string) {
    await request('/trips/' + encodeURIComponent(tripId) + '/members/me', { method: 'DELETE', csrf: true })
  },

  async deleteTrip(tripId: string) {
    await request('/trips/' + encodeURIComponent(tripId), { method: 'DELETE', csrf: true })
  },

  createTrip: (trip: TripFields) =>
    readJson<Trip>('/trips', { method: 'POST', body: trip, csrf: true }),

  updateTrip: (tripId: string, fields: Partial<TripFields>) =>
    readJson<Trip>('/trips/' + encodeURIComponent(tripId), { method: 'PATCH', body: fields, csrf: true }),

  invitation: (token: string, signal: AbortSignal) =>
    readJson<InvitationPreview>('/invitations/' + encodeURIComponent(token), { signal }),

  acceptInvitation: (token: string) =>
    readJson<{ tripId: string }>('/invitations/' + encodeURIComponent(token) + '/accept', {
      method: 'POST',
      csrf: true,
    }),

  createInvitation: (tripId: string) =>
    readJson<CreatedInvitation>('/trips/' + encodeURIComponent(tripId) + '/invitations', {
      method: 'POST',
      csrf: true,
    }),

  async revokeInvitation(tripId: string, invitationId: string) {
    await request(
      '/trips/' + encodeURIComponent(tripId) + '/invitations/' + encodeURIComponent(invitationId),
      { method: 'DELETE', csrf: true },
    )
  },

  myEvents: (signal: AbortSignal) => readJson<EventSummary[]>('/users/me/events', { signal }),

  event: (eventId: string, signal: AbortSignal) => readJson<SingleEvent>(eventEndpoint(eventId), { signal }),

  createEvent: (fields: EventFields) =>
    readJson<SingleEvent>('/events', { method: 'POST', body: fields, csrf: true }),

  updateEvent: (eventId: string, fields: Partial<EventFields>) =>
    readJson<SingleEvent>(eventEndpoint(eventId), { method: 'PATCH', body: fields, csrf: true }),

  completeEvent: (eventId: string) =>
    readJson<SingleEvent>(eventEndpoint(eventId) + '/complete', { method: 'POST', csrf: true }),

  cancelEvent: (eventId: string) =>
    readJson<SingleEvent>(eventEndpoint(eventId) + '/cancel', { method: 'POST', csrf: true }),

  async activeEventInvitation(eventId: string, signal: AbortSignal) {
    try {
      return await readJson<ActiveEventInvitation>(eventEndpoint(eventId) + '/invitations', { signal })
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) return null
      throw error
    }
  },

  createEventInvitation: (eventId: string) =>
    readJson<CreatedInvitation>(eventEndpoint(eventId) + '/invitations', { method: 'POST', csrf: true }),

  async revokeEventInvitation(eventId: string, invitationId: string) {
    await request(eventEndpoint(eventId) + '/invitations/' + encodeURIComponent(invitationId), {
      method: 'DELETE', csrf: true,
    })
  },

  eventInvitation: (token: string, signal: AbortSignal) =>
    readJson<EventInvitationPreview>(eventInvitationEndpoint(token), { signal }),

  acceptEventInvitation: (token: string) =>
    readJson<{ eventId: string }>(eventInvitationEndpoint(token) + '/accept', { method: 'POST', csrf: true }),

  ideas: (tripId: string, signal: AbortSignal) =>
    readJson<Idea[]>(tripIdeasEndpoint(tripId), { signal }),

  idea: (tripId: string, ideaId: string, signal?: AbortSignal) =>
    readJson<Idea>(ideaEndpoint(tripId, ideaId), { signal }),

  async createIdea(tripId: string, fields: IdeaFields) {
    const response = await request(tripIdeasEndpoint(tripId), {
      method: 'POST',
      body: fields,
      csrf: true,
    })
    const id = response.headers.get('Location')?.split('/').at(-1)
    return id && /^[0-9a-f-]{36}$/i.test(id) ? id : undefined
  },

  updateIdea: (tripId: string, ideaId: string, fields: IdeaFields) =>
    readJson<Idea>(ideaEndpoint(tripId, ideaId), { method: 'PATCH', body: fields, csrf: true }),

  async deleteIdea(tripId: string, ideaId: string) {
    await request(ideaEndpoint(tripId, ideaId), { method: 'DELETE', csrf: true })
  },

  async setIdeaVote(tripId: string, ideaId: string, vote: boolean) {
    await request(ideaEndpoint(tripId, ideaId) + '/votes/me', {
      method: vote ? 'POST' : 'DELETE',
      csrf: true,
    })
  },

  ideaComments: (tripId: string, ideaId: string, signal: AbortSignal) =>
    readJson<IdeaComment[]>(ideaCommentsEndpoint(tripId, ideaId), { signal }),

  createIdeaComment: (tripId: string, ideaId: string, text: string) =>
    readJson<IdeaComment>(ideaCommentsEndpoint(tripId, ideaId), {
      method: 'POST',
      body: { text },
      csrf: true,
    }),

  async deleteIdeaComment(tripId: string, ideaId: string, commentId: string) {
    await request(ideaCommentsEndpoint(tripId, ideaId) + '/' + encodeURIComponent(commentId), {
      method: 'DELETE',
      csrf: true,
    })
  },

  schedule: (tripId: string, signal: AbortSignal) =>
    readJson<ScheduleItem[]>(scheduleEndpoint(tripId), { signal }),

  createScheduleItem: (tripId: string, fields: ScheduleFields) =>
    readJson<ScheduleItem>(scheduleEndpoint(tripId), { method: 'POST', body: fields, csrf: true }),

  updateScheduleItem: (tripId: string, itemId: string, times: ScheduleTimes) =>
    readJson<ScheduleItem>(scheduleEndpoint(tripId) + '/' + encodeURIComponent(itemId), {
      method: 'PATCH',
      body: times,
      csrf: true,
    }),

  async deleteScheduleItem(tripId: string, itemId: string) {
    await request(scheduleEndpoint(tripId) + '/' + encodeURIComponent(itemId), { method: 'DELETE', csrf: true })
  },
}
