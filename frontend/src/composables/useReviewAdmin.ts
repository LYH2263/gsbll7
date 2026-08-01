import { ref, computed } from 'vue'
import { getStorage } from '@/utils/storage'
import type { Review, ReviewStatus } from './useReviews'

/**
 * Admin-side review operations logic: filtering/pagination, single & batch
 * approve/hide, official reply, reply-template CRUD, sensitive-word CRUD,
 * report handling, and CSV export. Page components only call and display.
 * Storage keys are shared with useReviews so the two stay in sync.
 */

const REVIEWS_KEY = 'attraction_reviews'
const TEMPLATES_KEY = 'review_reply_templates'
const WORDS_KEY = 'review_sensitive_words'
const REPORTS_KEY = 'review_reports'

const DEFAULT_TEMPLATES = [
  { id: 1, title: '感谢好评', content: '感谢您的支持与肯定，我们会继续努力为您提供优质的游览体验！' },
  { id: 2, title: '致歉改进', content: '非常抱歉给您带来了不好的体验，我们已记录您的反馈并会尽快改进。' }
]

const DEFAULT_WORDS = ['垃圾', '骗子', '广告']

export interface ReplyTemplate {
  id: number
  title: string
  content: string
}

export interface SensitiveWord {
  id: number
  word: string
}

export interface ReviewReport {
  id: number
  reviewId: number
  reporterId: string
  reason: string
  status: 'pending' | 'rejected' | 'hidden'
  createdAt: number
  handleTime: number | null
}

export interface ReviewFilter {
  attractionId?: number | ''
  rating?: number | ''
  status?: ReviewStatus | ''
  tag?: string
  start?: string
  end?: string
}

const readReviews = (): Review[] => {
  const list = getStorage<Review[]>(REVIEWS_KEY, [])
  if (!Array.isArray(list)) return []
  return list.map(r => ({
    ...r,
    status: r.status ?? 'approved',
    officialReply: r.officialReply ?? '',
    replyTime: r.replyTime ?? null,
    tags: r.tags ?? [],
    orderId: r.orderId ?? ''
  }))
}

const writeReviews = (reviews: Review[]) => {
  localStorage.setItem(REVIEWS_KEY, JSON.stringify(reviews))
  window.dispatchEvent(new Event('reviews-updated'))
}

export function useReviewAdmin() {
  const reviews = ref<Review[]>(readReviews())
  const templates = ref<ReplyTemplate[]>([])
  const words = ref<SensitiveWord[]>([])
  const reports = ref<ReviewReport[]>([])

  const refresh = () => {
    reviews.value = readReviews()
    loadTemplates()
    loadWords()
    loadReports()
  }

  // ---------- Workbench: filter + paginate ----------
  const applyFilter = (list: Review[], f: ReviewFilter): Review[] => {
    let result = [...list]
    if (f.attractionId) result = result.filter(r => r.attractionId === Number(f.attractionId))
    if (f.rating) result = result.filter(r => r.rating === Number(f.rating))
    if (f.status) result = result.filter(r => r.status === f.status)
    if (f.tag) result = result.filter(r => (r.tags || []).includes(f.tag as string))
    if (f.start) {
      const s = new Date(f.start).setHours(0, 0, 0, 0)
      result = result.filter(r => r.createdAt >= s)
    }
    if (f.end) {
      const e = new Date(f.end).setHours(23, 59, 59, 999)
      result = result.filter(r => r.createdAt <= e)
    }
    return result.sort((a, b) => b.createdAt - a.createdAt)
  }

  const filteredCount = (filter: ReviewFilter) =>
    computed(() => applyFilter(reviews.value, filter).length)

  const paged = (filter: ReviewFilter, page: number, size: number) =>
    computed(() => {
      const list = applyFilter(reviews.value, filter)
      const startIdx = (page - 1) * size
      return list.slice(startIdx, startIdx + size)
    })

  // ---------- Status operations ----------
  const setStatus = (id: number, status: ReviewStatus) => {
    const all = readReviews()
    const target = all.find(r => r.id === id)
    if (target) {
      target.status = status
      writeReviews(all)
      reviews.value = all
    }
  }

  const approve = (id: number) => setStatus(id, 'approved')
  const hide = (id: number) => setStatus(id, 'hidden')

  const batchSetStatus = (ids: number[], status: ReviewStatus) => {
    const all = readReviews()
    all.forEach(r => {
      if (ids.includes(r.id)) r.status = status
    })
    writeReviews(all)
    reviews.value = all
  }

  // ---------- Official reply ----------
  const reply = (id: number, content: string) => {
    const all = readReviews()
    const target = all.find(r => r.id === id)
    if (target) {
      target.officialReply = content
      target.replyTime = Date.now()
      writeReviews(all)
      reviews.value = all
    }
  }

  // ---------- Reply templates CRUD ----------
  const loadTemplates = () => {
    const stored = getStorage<ReplyTemplate[]>(TEMPLATES_KEY, [])
    if (!Array.isArray(stored) || stored.length === 0) {
      templates.value = [...DEFAULT_TEMPLATES]
      localStorage.setItem(TEMPLATES_KEY, JSON.stringify(templates.value))
    } else {
      templates.value = stored
    }
  }
  const saveTemplates = () => {
    localStorage.setItem(TEMPLATES_KEY, JSON.stringify(templates.value))
  }
  const addTemplate = (title: string, content: string) => {
    templates.value.unshift({ id: Date.now(), title, content })
    saveTemplates()
  }
  const updateTemplate = (id: number, title: string, content: string) => {
    const t = templates.value.find(x => x.id === id)
    if (t) {
      t.title = title
      t.content = content
      saveTemplates()
    }
  }
  const removeTemplate = (id: number) => {
    templates.value = templates.value.filter(t => t.id !== id)
    saveTemplates()
  }

  // ---------- Sensitive words CRUD ----------
  const loadWords = () => {
    const stored = getStorage<string[] | SensitiveWord[]>(WORDS_KEY, [])
    if (!Array.isArray(stored) || stored.length === 0) {
      words.value = DEFAULT_WORDS.map((w, i) => ({ id: i + 1, word: w }))
      localStorage.setItem(WORDS_KEY, JSON.stringify(DEFAULT_WORDS))
    } else {
      // Stored as plain string[] (shared with useReviews); wrap for table display
      words.value = (stored as string[]).map((w, i) => ({ id: i + 1, word: w }))
    }
  }
  const persistWords = () => {
    localStorage.setItem(WORDS_KEY, JSON.stringify(words.value.map(w => w.word)))
  }
  const addWord = (word: string) => {
    if (!word || words.value.some(w => w.word === word)) return false
    words.value.push({ id: Date.now(), word })
    persistWords()
    return true
  }
  const removeWord = (id: number) => {
    words.value = words.value.filter(w => w.id !== id)
    persistWords()
  }

  // ---------- Reports ----------
  const loadReports = () => {
    reports.value = getStorage<ReviewReport[]>(REPORTS_KEY, [])
  }
  const saveReports = () => {
    localStorage.setItem(REPORTS_KEY, JSON.stringify(reports.value))
    window.dispatchEvent(new Event('reports-updated'))
  }
  const pendingReports = computed(() => reports.value.filter(r => r.status === 'pending'))

  /**
   * Handles a report. action='reject' dismisses it; action='hide' hides the related review.
   */
  const handleReport = (id: number, action: 'reject' | 'hide') => {
    const report = reports.value.find(r => r.id === id)
    if (!report) return
    if (action === 'reject') {
      report.status = 'rejected'
    } else {
      report.status = 'hidden'
      hide(report.reviewId)
    }
    report.handleTime = Date.now()
    saveReports()
  }

  const reviewById = (id: number) => reviews.value.find(r => r.id === id)

  // ---------- CSV export ----------
  const escapeCsv = (val: unknown) => {
    const s = val === null || val === undefined ? '' : String(val)
    return `"${s.replace(/"/g, '""')}"`
  }

  const exportCsv = () => {
    const header = ['id', '景点', '用户', '评分', '状态', '标签', '评价内容', '官方回复', '提交时间']
    const rows = applyFilter(reviews.value, {}).map(r => [
      r.id,
      r.attractionName,
      r.username,
      r.rating,
      r.status,
      (r.tags || []).join('/'),
      r.content,
      r.officialReply,
      new Date(r.createdAt).toLocaleString()
    ])
    const csv =
      '\uFEFF' +
      [header, ...rows].map(row => row.map(escapeCsv).join(',')).join('\r\n')
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `reviews_${Date.now()}.csv`
    link.click()
    URL.revokeObjectURL(url)
  }

  return {
    reviews,
    templates,
    words,
    reports,
    pendingReports,
    refresh,
    filteredCount,
    paged,
    approve,
    hide,
    batchSetStatus,
    reply,
    addTemplate,
    updateTemplate,
    removeTemplate,
    addWord,
    removeWord,
    handleReport,
    reviewById,
    exportCsv
  }
}
