import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import {
  Activity,
  BedDouble,
  Bell,
  Boxes,
  CalendarDays,
  CreditCard,
  FileHeart,
  FlaskConical,
  LayoutDashboard,
  LogOut,
  Menu,
  MessageSquareText,
  ShieldCheck,
  Sparkles,
  Stethoscope,
  UserCircle2,
  Users,
  Wrench,
  X,
} from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { notificationsApi } from '../services/hospitalApi'
import { StatusBadge } from '../components/StatusBadge'
import { AI_BASE_URL, ChatAssistantPanel } from '../components/ChatAssistantPanel'

const NAV_GROUPS = [
  {
    group: 'Overview',
    items: [
      { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard, roles: ['ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT'] },
      { to: '/notifications', label: 'Notifications', icon: Bell, roles: ['ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT'] },
    ],
  },
  {
    group: 'Clinical Care',
    items: [
      { to: '/patients', label: 'Patients', icon: UserCircle2, roles: ['ADMIN', 'DOCTOR', 'STAFF', 'BILLING'] },
      { to: '/doctors', label: 'Doctors & Schedules', icon: Stethoscope, roles: ['ADMIN', 'DOCTOR', 'STAFF', 'PATIENT'] },
      { to: '/appointments', label: 'Appointments', icon: CalendarDays, roles: ['ADMIN', 'DOCTOR', 'STAFF', 'PATIENT'] },
      { to: '/medical-records', label: 'Medical Records', icon: FileHeart, roles: ['ADMIN', 'DOCTOR', 'PATIENT'] },
      { to: '/diagnostics', label: 'Diagnostics & Lab', icon: FlaskConical, roles: ['ADMIN', 'DOCTOR', 'STAFF', 'PATIENT'] },
    ],
  },
  {
    group: 'Operations & Finance',
    items: [
      { to: '/beds-admissions', label: 'Beds & Admissions', icon: BedDouble, roles: ['ADMIN', 'STAFF', 'PATIENT'] },
      { to: '/equipment', label: 'Equipment', icon: Wrench, roles: ['ADMIN', 'STAFF'] },
      { to: '/inventory', label: 'Inventory', icon: Boxes, roles: ['ADMIN', 'STAFF'] },
      { to: '/billing', label: 'Billing & Invoices', icon: CreditCard, roles: ['ADMIN', 'BILLING', 'PATIENT'] },
    ],
  },
  {
    group: 'Intelligence & Admin',
    items: [
      { to: '/ai-intelligence', label: 'Hospital Intelligence', icon: Sparkles, roles: ['ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT'] },
      { to: '/users', label: 'Users & Roles', icon: Users, roles: ['ADMIN'] },
      { to: '/admin-audit', label: 'Audit & Settings', icon: ShieldCheck, roles: ['ADMIN'] },
    ],
  },
]

function resolveLabel(item, role) {
  if (role === 'DOCTOR' && item.to === '/doctors') return 'My Schedule'
  if (role === 'DOCTOR' && item.to === '/patients') return 'Assigned Patients'
  if (role === 'PATIENT' && item.to === '/ai-intelligence') return 'AI Care Assistant'
  return item.label
}

function getInitials(name) {
  if (!name) return 'U'
  const parts = String(name).trim().split(/\s+/)
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase()
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase()
}

export function DashboardLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const [unreadCount, setUnreadCount] = useState(0)
  const [chatDrawerOpen, setChatDrawerOpen] = useState(false)
  const [aiStatus, setAiStatus] = useState('online')

  useEffect(() => {
    if (!user) return
    notificationsApi
      .list({ unreadOnly: true, page: 0, size: 1 })
      .then((res) => setUnreadCount(res.totalElements || 0))
      .catch(() => {})
  }, [user, location.pathname])

  useEffect(() => {
    if (!user) return
    fetch(`${AI_BASE_URL}/health`, { method: 'GET' })
      .then((res) => setAiStatus(res.ok ? 'online' : 'offline'))
      .catch(() => setAiStatus('offline'))
  }, [user])

  useEffect(() => {
    setChatDrawerOpen(false)
  }, [location.pathname])

  const visibleGroups = NAV_GROUPS.map((grp) => ({
    ...grp,
    items: grp.items.filter((item) => item.roles.includes(user?.role)),
  })).filter((grp) => grp.items.length > 0)

  const currentItem = visibleGroups
    .flatMap((g) => g.items)
    .find((item) => location.pathname === item.to)
  const activePageTitle =
    location.pathname === '/profile'
      ? 'Account & Security'
      : currentItem
        ? resolveLabel(currentItem, user?.role)
        : 'Hospital Workspace'

  const handleLogout = async () => {
    await logout()
    navigate('/login')
  }

  return (
    <div className="min-h-screen flex">
      {sidebarOpen && (
        <div
          className="fixed inset-0 bg-slate-900/50 backdrop-blur-[2px] z-30 lg:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        className={`fixed lg:sticky lg:top-0 lg:h-screen inset-y-0 left-0 z-40 w-64 bg-gradient-to-b from-[#071E26] via-[#0B2E3A] to-[#061A21] text-slate-200 border-r border-white/10 flex flex-col transition-transform duration-200 shadow-2xl overflow-hidden ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
        }`}
      >
        <div className="pointer-events-none absolute -top-16 -left-16 w-56 h-56 rounded-full bg-teal-400/15 blur-3xl" />
        <div className="pointer-events-none absolute bottom-12 -right-16 w-48 h-48 rounded-full bg-cyan-500/10 blur-3xl" />
        <div className="h-16 px-4 flex items-center justify-between border-b border-white/10 shrink-0">
          <Link to="/dashboard" className="flex items-center gap-3 min-w-0">
            <div className="w-9 h-9 rounded-xl bg-gradient-to-br from-teal-400 to-[#0F5C6E] flex items-center justify-center text-white shrink-0 shadow-md shadow-teal-950/40 ring-1 ring-white/20">
              <Activity className="w-4 h-4" />
            </div>
            <div className="min-w-0">
              <p className="font-display font-bold text-[15px] tracking-tight text-white truncate">MediIntel</p>
              <p className="text-[11px] text-teal-200/70 truncate">Clinical Suite</p>
            </div>
          </Link>
          <button
            type="button"
            onClick={() => setSidebarOpen(false)}
            aria-label="Close navigation menu"
            className="lg:hidden p-1.5 rounded-lg text-slate-300 hover:text-white hover:bg-white/10"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto px-3 py-5 space-y-6" aria-label="Main navigation">
          {visibleGroups.map((group) => (
            <div key={group.group}>
              <p className="px-3 mb-2 text-[10px] font-bold uppercase tracking-widest text-teal-200/45">
                {group.group}
              </p>
              <div className="space-y-1">
                {group.items.map((item) => {
                  const Icon = item.icon
                  const displayLabel = resolveLabel(item, user?.role)
                  return (
                    <NavLink
                      key={item.to}
                      to={item.to}
                      onClick={() => setSidebarOpen(false)}
                      className={({ isActive }) =>
                        `group flex items-center justify-between px-3 py-2.5 rounded-xl text-[13px] transition-all border ${
                          isActive
                            ? 'bg-white/12 text-white border-white/15 font-semibold shadow-sm'
                            : 'border-transparent text-slate-300/85 hover:bg-white/6 hover:text-white font-medium'
                        }`
                      }
                    >
                      {({ isActive }) => (
                        <>
                          <span className="flex items-center gap-2.5 min-w-0">
                            <Icon className={`w-4 h-4 shrink-0 transition-colors ${isActive ? 'text-teal-300' : 'text-slate-400 group-hover:text-teal-200'}`} />
                            <span className="truncate">{displayLabel}</span>
                          </span>
                          {item.to === '/notifications' && unreadCount > 0 && (
                            <span className="px-2 py-0.5 text-[10px] font-bold tabular-nums rounded-full bg-rose-500 text-white shadow-sm">
                              {unreadCount}
                            </span>
                          )}
                        </>
                      )}
                    </NavLink>
                  )
                })}
              </div>
            </div>
          ))}
        </nav>

        <div className="p-3 border-t border-white/10 bg-black/15 shrink-0">
          <Link
            to="/profile"
            onClick={() => setSidebarOpen(false)}
            className="flex items-center gap-2.5 px-2.5 py-2 rounded-xl hover:bg-white/8 border border-transparent hover:border-white/10 transition-all"
          >
            <div className="w-8 h-8 rounded-full bg-gradient-to-br from-teal-400/25 to-cyan-500/20 text-teal-200 border border-teal-300/30 flex items-center justify-center text-xs font-bold shrink-0">
              {getInitials(user?.fullName)}
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-xs font-semibold text-white truncate">{user?.fullName}</p>
              <p className="text-[11px] text-teal-200/70 truncate">{user?.role}</p>
            </div>
          </Link>
        </div>
      </aside>

      <div className="flex-1 flex flex-col min-w-0">
        <header className="h-16 bg-white/80 backdrop-blur-md border-b border-slate-200/70 px-4 sm:px-6 flex items-center justify-between gap-4 sticky top-0 z-20">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open navigation menu"
              className="lg:hidden p-2 rounded-xl text-slate-600 hover:bg-slate-100 border border-slate-200"
            >
              <Menu className="w-4 h-4" />
            </button>
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <h1 className="font-display text-sm font-bold text-slate-900 truncate">{activePageTitle}</h1>
                <span className="hidden md:inline-block text-slate-300">/</span>
                <span className="hidden md:inline-block text-xs text-slate-500 truncate">
                  MediIntel Multispecialty Hospital
                </span>
              </div>
              <p className="text-[11px] text-slate-400 hidden sm:block truncate">{user?.email}</p>
            </div>
          </div>

          <div className="flex items-center gap-2.5 shrink-0">
            <div className="hidden sm:block">
              <StatusBadge value={user?.role} />
            </div>

            {location.pathname !== '/ai-intelligence' && (
              <button
                type="button"
                onClick={() => setChatDrawerOpen(true)}
                className="inline-flex items-center gap-1.5 h-9 px-3.5 rounded-full bg-gradient-to-r from-[#0F5C6E] to-[#0E7490] hover:from-[#0B4A59] hover:to-[#0C6178] text-white text-xs font-medium shadow-sm shadow-teal-900/15 transition-all active:scale-[0.98]"
              >
                <Sparkles className="w-3.5 h-3.5 text-teal-200" />
                <span className="hidden md:inline">AI Chat</span>
              </button>
            )}

            <Link
              to="/notifications"
              className="relative inline-flex items-center justify-center w-9 h-9 rounded-full border border-slate-200 bg-white text-slate-600 hover:bg-slate-50 hover:text-slate-900 transition-colors"
              title="Notifications"
              aria-label="Notifications"
            >
              <Bell className="w-4 h-4" />
              {unreadCount > 0 && (
                <span className="absolute top-1.5 right-1.5 w-2 h-2 rounded-full bg-rose-600 ring-2 ring-white" />
              )}
            </Link>

            <Link to="/profile" className="btn-secondary hidden sm:inline-flex">
              Profile
            </Link>

            <button type="button" onClick={handleLogout} className="btn-secondary">
              <LogOut className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">Sign Out</span>
            </button>
          </div>
        </header>

        <main className="flex-1 p-5 sm:p-7 max-w-[1440px] w-full mx-auto">
          <Outlet />
        </main>
      </div>

      {location.pathname !== '/ai-intelligence' && !chatDrawerOpen && (
        <button
          type="button"
          onClick={() => setChatDrawerOpen(true)}
          aria-label="Open MediIntel AI Chatbot"
          className="fixed bottom-6 right-6 z-30 inline-flex items-center gap-2 px-5 py-3 rounded-full bg-gradient-to-r from-[#0B3B48] via-[#0F5C6E] to-[#0E7490] hover:shadow-xl hover:-translate-y-0.5 text-white text-xs font-semibold shadow-lg shadow-teal-950/25 ring-1 ring-white/15 transition-all"
        >
          <MessageSquareText className="w-4 h-4 text-teal-200" />
          <span>{user?.role === 'PATIENT' ? 'Care Assistant' : 'Ask AI'}</span>
        </button>
      )}

      {chatDrawerOpen && (
        <div className="fixed inset-0 z-50 flex justify-end">
          <div
            className="fixed inset-0 bg-slate-900/35 backdrop-blur-[1px]"
            onClick={() => setChatDrawerOpen(false)}
          />
          <div className="relative z-10 w-full max-w-lg h-full p-3 sm:p-4 flex flex-col">
            <ChatAssistantPanel
              compact
              aiStatus={aiStatus}
              onStatusChange={setAiStatus}
              onClose={() => setChatDrawerOpen(false)}
            />
          </div>
        </div>
      )}
    </div>
  )
}
