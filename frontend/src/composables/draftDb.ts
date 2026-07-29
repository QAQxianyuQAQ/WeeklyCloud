import Dexie, { type EntityTable } from 'dexie'

export interface DraftSections {
  progress: string
  problem: string
  noBlock: boolean
  plan: string
  idea: string
}

export interface ReportDraft {
  key: string
  userId: string
  weekStart: string
  title: string
  departmentId: string
  sections: DraftSections
  tags: string[]
  visibility: 'ALL' | 'DEPARTMENT' | 'PRIVATE'
  media: Array<{
    id: string
    url: string
    mimeType: 'image/jpeg' | 'image/png' | 'image/webp'
    sizeBytes: number
    width: number
    height: number
    altText?: string | null
  }>
  updatedAt: number
}

class DraftDatabase extends Dexie {
  drafts!: EntityTable<ReportDraft, 'key'>

  constructor() {
    super('sacc-weekly-drafts')
    this.version(1).stores({ drafts: 'key, userId, weekStart, updatedAt' })
  }
}

export const draftDb = new DraftDatabase()
const MAX_AGE = 30 * 24 * 60 * 60 * 1000

export function draftKey(userId: string, weekStart: string) {
  return `${userId}:${weekStart}`
}

export async function saveDraft(draft: Omit<ReportDraft, 'key' | 'updatedAt'>) {
  await draftDb.drafts.put({
    ...draft,
    key: draftKey(draft.userId, draft.weekStart),
    updatedAt: Date.now(),
  })
}

export async function getDraft(userId: string, weekStart: string) {
  const draft = await draftDb.drafts.get(draftKey(userId, weekStart))
  if (!draft) return undefined
  if (Date.now() - draft.updatedAt > MAX_AGE) {
    await draftDb.drafts.delete(draft.key)
    return undefined
  }
  return draft
}

export async function removeDraft(userId: string, weekStart: string) {
  await draftDb.drafts.delete(draftKey(userId, weekStart))
}

export async function clearUserDrafts(userId: string) {
  await draftDb.drafts.where('userId').equals(userId).delete()
}

export async function cleanupExpiredDrafts() {
  await draftDb.drafts.where('updatedAt').below(Date.now() - MAX_AGE).delete()
}
