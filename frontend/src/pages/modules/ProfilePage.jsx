import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { usersApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'

export function ProfilePage() {
  const { user, refreshUser, logout } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()
  const [profile, setProfile] = useState({ fullName: '', phone: '' })
  const [pwForm, setPwForm] = useState({ currentPassword: '', newPassword: '' })

  useEffect(() => {
    if (user) {
      setProfile({ fullName: user.fullName || '', phone: user.phone || '' })
    }
  }, [user])

  const handleSaveProfile = async (e) => {
    e.preventDefault()
    try {
      await usersApi.updateMe(profile)
      await refreshUser()
      showToast('Profile updated')
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleChangePassword = async (e) => {
    e.preventDefault()
    try {
      await usersApi.changePassword(pwForm)
      showToast('Password updated. Please sign in again.')
      await logout()
      navigate('/login')
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="max-w-2xl space-y-6">
      <PageHeader
        title="My Profile & Security"
        description={`${user?.email || ''}${user?.patientCode ? ` • ${user.patientCode}` : ''}`}
        meta={user?.role && <StatusBadge value={user.role} />}
      />

      <SectionCard title="Personal Information">
        <form onSubmit={handleSaveProfile} className="space-y-4">
          <div>
            <label className="field-label">Full Name *</label>
            <input required minLength={2} value={profile.fullName} onChange={(e) => setProfile((p) => ({ ...p, fullName: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Phone</label>
            <input value={profile.phone} onChange={(e) => setProfile((p) => ({ ...p, phone: e.target.value }))} className="field-input" />
          </div>
          <div className="pt-2">
            <button type="submit" className="btn-primary">Save Profile</button>
          </div>
        </form>
      </SectionCard>

      <SectionCard title="Change Password" subtitle="After changing your password, you will be asked to sign in again.">
        <form onSubmit={handleChangePassword} className="space-y-4">
          <div>
            <label className="field-label">Current Password *</label>
            <input type="password" required value={pwForm.currentPassword} onChange={(e) => setPwForm((p) => ({ ...p, currentPassword: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">New Password (min 8 chars) *</label>
            <input type="password" required minLength={8} value={pwForm.newPassword} onChange={(e) => setPwForm((p) => ({ ...p, newPassword: e.target.value }))} className="field-input" />
          </div>
          <div className="pt-2">
            <button type="submit" className="btn-secondary">Update Password</button>
          </div>
        </form>
      </SectionCard>
    </div>
  )
}
