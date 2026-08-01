import { getStorage } from '@/utils/storage'

export type NotificationType = 'REPLY' | 'FEATURED' | 'REPORT' | 'TASK'

export interface NotificationItem {
  id: number
  /** 接收人：用户名为用户通知；"admin" 为管理员通知 */
  recipient: string
  /** REPLY 官方回复 / FEATURED 设为精选 / REPORT 举报结果 / TASK 任务到期提醒 */
  type: NotificationType
  title: string
  content: string
  /** 关联业务 id（任务提醒等场景去重） */
  relatedId?: number
  read: boolean
  createdAt: number
}

const NOTIFICATION_KEY = 'notifications'

export const NOTIFICATION_TYPE_META: Record<NotificationType, { label: string; type: string }> = {
  REPLY: { label: '官方回复', type: 'success' },
  FEATURED: { label: '精选', type: 'warning' },
  REPORT: { label: '举报结果', type: 'danger' },
  TASK: { label: '任务提醒', type: 'primary' }
}

const notify = () => window.dispatchEvent(new Event('notifications-updated'))

export const loadAllNotifications = (): NotificationItem[] =>
  getStorage<NotificationItem[]>(NOTIFICATION_KEY, [])

/** 写入站内通知；relatedId 非空时按 recipient+type+relatedId 去重 */
export const pushNotification = (input: {
  recipient: string
  type: NotificationType
  title: string
  content: string
  relatedId?: number
}): NotificationItem | null => {
  if (!input.recipient) return null
  const all = loadAllNotifications()
  if (
    input.relatedId !== undefined &&
    all.some(n => n.recipient === input.recipient && n.type === input.type && n.relatedId === input.relatedId)
  ) {
    return null
  }
  const item: NotificationItem = {
    id: Date.now() + Math.floor(Math.random() * 1000),
    recipient: input.recipient,
    type: input.type,
    title: input.title,
    content: input.content,
    relatedId: input.relatedId,
    read: false,
    createdAt: Date.now()
  }
  all.unshift(item)
  localStorage.setItem(NOTIFICATION_KEY, JSON.stringify(all))
  notify()
  return item
}

/** 通知列表（新→旧） */
export const listNotifications = (recipient: string): NotificationItem[] =>
  loadAllNotifications().filter(n => n.recipient === recipient)

export const unreadCount = (recipient: string): number =>
  listNotifications(recipient).filter(n => !n.read).length

/** 标记已读（仅本人/本角色可操作） */
export const markNotificationRead = (id: number, recipient: string): boolean => {
  const all = loadAllNotifications()
  const target = all.find(n => n.id === id)
  if (!target || target.recipient !== recipient) return false
  target.read = true
  localStorage.setItem(NOTIFICATION_KEY, JSON.stringify(all))
  notify()
  return true
}

export const markAllNotificationsRead = (recipient: string) => {
  const all = loadAllNotifications()
  all.forEach(n => {
    if (n.recipient === recipient) n.read = true
  })
  localStorage.setItem(NOTIFICATION_KEY, JSON.stringify(all))
  notify()
}

export function useNotifications() {
  return {
    pushNotification,
    listNotifications,
    unreadCount,
    markNotificationRead,
    markAllNotificationsRead
  }
}
