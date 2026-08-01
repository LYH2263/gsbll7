import { getStorage } from '@/utils/storage'
import {
  loadAllReviews,
  loadAllReports,
  REVIEW_TAGS,
  REVIEW_STATUS_META,
  type Review,
  type ReviewReport,
  type ReviewStatus,
  type ReportStatus
} from './useReviews'
import { grantPoints, POINTS_FOR_REVIEW_APPROVED } from './usePoints'
import { pushNotification } from './useNotifications'

export interface ReviewQuery {
  attractionId?: number | ''
  rating?: number | ''
  status?: ReviewStatus | ''
  tag?: string
  startTime?: number | null
  endTime?: number | null
}

export interface AdminReviewItem extends Review {
  /** 关联订单号（无有效订单为空字符串） */
  orderId: string
}

export interface ReplyTemplate {
  id: number
  title: string
  content: string
}

const TEMPLATE_KEY = 'reply_templates'

/** 默认回复模板（首次使用初始化） */
const DEFAULT_TEMPLATES: ReplyTemplate[] = [
  { id: 1, title: '感谢好评', content: '尊敬的游客，感谢您的认可与好评！黄山风景区期待您的再次光临，祝您旅途愉快！' },
  { id: 2, title: '歉意与改进', content: '尊敬的游客，非常抱歉给您带来了不好的体验。我们已记录您反馈的问题并安排专人跟进改进，期待下次为您提供更好的服务。' }
]

const notify = () => window.dispatchEvent(new Event('reviews-updated'))

// ---------------- 审核工作台查询 ----------------

const findOrderId = (spotName: string, username: string): string => {
  const orders = getStorage<any[]>('all_orders', [])
  const order = orders.find(
    (o: any) => o.user === username && o.spot === spotName && o.status !== 'cancelled'
  )
  return order ? order.orderId : ''
}

const filterReviews = (query: ReviewQuery): AdminReviewItem[] => {
  return loadAllReviews()
    .filter(r => !query.attractionId || r.attractionId === query.attractionId)
    .filter(r => !query.rating || r.rating === query.rating)
    .filter(r => !query.status || r.status === query.status)
    .filter(r => !query.tag || r.tags.includes(query.tag))
    .filter(r => !query.startTime || r.createdAt >= query.startTime)
    .filter(r => !query.endTime || r.createdAt <= query.endTime)
    .sort((a, b) => b.createdAt - a.createdAt)
    .map(r => ({ ...r, orderId: findOrderId(r.spotName, r.username) }))
}

/** 审核工作台分页查询：按景点、评分、状态、标签、时间范围筛选 */
export const queryReviews = (
  query: ReviewQuery,
  page: number,
  pageSize: number
): { total: number; list: AdminReviewItem[] } => {
  const filtered = filterReviews(query)
  const from = (page - 1) * pageSize
  return { total: filtered.length, list: filtered.slice(from, from + pageSize) }
}

// ---------------- 审核操作 ----------------

/** 单条/批量 通过、隐藏 */
export const setReviewStatus = (ids: number[], status: ReviewStatus): number => {
  const reviews = loadAllReviews()
  let count = 0
  reviews.forEach(r => {
    if (ids.includes(r.id)) {
      r.status = status
      count++
      // 评价通过 → 发放积分（幂等）
      if (status === 'approved') {
        grantPoints(r.username, POINTS_FOR_REVIEW_APPROVED, 'REVIEW_APPROVED', r.id)
      }
    }
  })
  localStorage.setItem('all_reviews', JSON.stringify(reviews))
  notify()
  return count
}

/** 官方回复：仅审核通过的评价可回复 */
export const replyToReview = (id: number, content: string): string => {
  const value = (content || '').trim()
  if (!value) return '回复内容不能为空'
  const reviews = loadAllReviews()
  const target = reviews.find(r => r.id === id)
  if (!target) return '评价不存在'
  if (target.status !== 'approved') return '仅审核通过的评价可以官方回复'
  target.officialReply = value
  target.replyTime = Date.now()
  localStorage.setItem('all_reviews', JSON.stringify(reviews))
  notify()
  // 官方回复 → 通知评价作者
  pushNotification({
    recipient: target.username,
    type: 'REPLY',
    title: '您的评价收到官方回复',
    content: `您在「${target.spotName}」的评价收到了官方回复：${value}`,
    relatedId: target.id
  })
  return ''
}

/** 评价打标签（多选，仅允许预置标签） */
export const updateReviewTags = (id: number, tags: string[]): string => {
  const reviews = loadAllReviews()
  const target = reviews.find(r => r.id === id)
  if (!target) return '评价不存在'
  target.tags = [...new Set(tags.filter(t => REVIEW_TAGS.includes(t)))]
  localStorage.setItem('all_reviews', JSON.stringify(reviews))
  notify()
  return ''
}

// ---------------- 举报处理 ----------------

export interface AdminReportItem extends ReviewReport {
  review?: Review
}

export const queryReports = (status?: ReportStatus | ''): AdminReportItem[] => {
  const reviews = loadAllReviews()
  return loadAllReports()
    .filter(r => !status || r.status === status)
    .sort((a, b) => b.createdAt - a.createdAt)
    .map(report => ({ ...report, review: reviews.find(r => r.id === report.reviewId) }))
}

const updateReport = (id: number, status: ReportStatus): string => {
  const reports = loadAllReports()
  const target = reports.find(r => r.id === id)
  if (!target) return '举报不存在'
  target.status = status
  target.handledAt = Date.now()
  localStorage.setItem('review_reports', JSON.stringify(reports))
  return ''
}

/** 驳回举报 */
export const rejectReport = (id: number): string => {
  const reports = loadAllReports()
  const target = reports.find(r => r.id === id)
  if (!target) return '举报不存在'
  const error = updateReport(id, 'rejected')
  if (!error) {
    pushNotification({
      recipient: target.reporter,
      type: 'REPORT',
      title: '您的举报已有处理结果',
      content: '经核实，您举报的评价未违规，将继续展示。感谢反馈。',
      relatedId: target.id
    })
    notify()
  }
  return error
}

/** 据此隐藏评价 */
export const hideByReport = (id: number): string => {
  const reports = loadAllReports()
  const target = reports.find(r => r.id === id)
  if (!target) return '举报不存在'
  setReviewStatus([target.reviewId], 'hidden')
  const error = updateReport(id, 'hidden')
  if (!error) {
    pushNotification({
      recipient: target.reporter,
      type: 'REPORT',
      title: '您的举报已有处理结果',
      content: '经核实，您举报的评价已被隐藏处理。感谢您对社区环境的维护。',
      relatedId: target.id
    })
  }
  return error
}

// ---------------- 回复模板 ----------------

export const getTemplates = (): ReplyTemplate[] => {
  const stored = localStorage.getItem(TEMPLATE_KEY)
  if (stored === null) {
    localStorage.setItem(TEMPLATE_KEY, JSON.stringify(DEFAULT_TEMPLATES))
    return [...DEFAULT_TEMPLATES]
  }
  return getStorage<ReplyTemplate[]>(TEMPLATE_KEY, [])
}

/** 新增/编辑模板（id 为 0 表示新增） */
export const saveTemplate = (template: ReplyTemplate): string => {
  if (!template.title.trim() || !template.content.trim()) return '模板标题与内容不能为空'
  const templates = getTemplates()
  if (template.id === 0) {
    templates.push({ ...template, id: Date.now() })
  } else {
    const idx = templates.findIndex(t => t.id === template.id)
    if (idx === -1) return '模板不存在'
    templates[idx] = { ...template }
  }
  localStorage.setItem(TEMPLATE_KEY, JSON.stringify(templates))
  return ''
}

export const deleteTemplate = (id: number) => {
  const templates = getTemplates().filter(t => t.id !== id)
  localStorage.setItem(TEMPLATE_KEY, JSON.stringify(templates))
}

// ---------------- 数据导出 ----------------

const csvCell = (value: unknown): string => `"${(value ?? '').toString().replace(/"/g, '""')}"`

const formatTime = (ts: number) => new Date(ts).toLocaleString()

/** 导出评价数据 CSV（带 BOM，Excel 可直接打开中文） */
export const exportReviewsCsv = (query: ReviewQuery): string => {
  const rows = filterReviews(query)
  const header = '评价ID,景点,用户,评分,状态,标签,评价内容,官方回复,评价时间\n'
  const body = rows
    .map(r =>
      [
        r.id,
        csvCell(r.spotName),
        csvCell(r.username),
        r.rating,
        csvCell(REVIEW_STATUS_META[r.status]?.label || r.status),
        csvCell(r.tags.join(' ')),
        csvCell(r.content),
        csvCell(r.officialReply || ''),
        csvCell(formatTime(r.createdAt))
      ].join(',')
    )
    .join('\n')
  return '﻿' + header + body
}

export function useReviewAdmin() {
  return {
    queryReviews,
    setReviewStatus,
    replyToReview,
    updateReviewTags,
    queryReports,
    rejectReport,
    hideByReport,
    getTemplates,
    saveTemplate,
    deleteTemplate,
    exportReviewsCsv
  }
}
