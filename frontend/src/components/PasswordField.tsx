import { useState } from 'react'

/** 密碼強度計分：長度、大小寫、數字、符號。回傳分數（0–5）與弱/中/強標籤。 */
function passwordStrength(password: string): { score: number; label: '弱' | '中' | '強' } {
  let score = 0
  if (password.length >= 8) score += 1
  if (password.length >= 12) score += 1
  if (/[a-z]/.test(password) && /[A-Z]/.test(password)) score += 1
  if (/\d/.test(password)) score += 1
  if (/[^A-Za-z0-9]/.test(password)) score += 1
  const label = score >= 4 ? '強' : score === 3 ? '中' : '弱'
  return { score, label }
}

interface Props {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  onBlur?: () => void
  error?: string
  autoComplete?: string
  /** 註冊/重設/改密碼時顯示強度條；登入不用。 */
  showStrength?: boolean
}

/** 密碼欄位：顯示/隱藏切換、欄位錯誤（aria-invalid/describedby）、選配強度提示。 */
export default function PasswordField({
  id,
  label,
  value,
  onChange,
  onBlur,
  error,
  autoComplete,
  showStrength = false,
}: Props) {
  const [visible, setVisible] = useState(false)
  const strength = passwordStrength(value)
  const errorId = `${id}-error`
  const strengthId = `${id}-strength`

  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <div className="password-field">
        <input
          id={id}
          type={visible ? 'text' : 'password'}
          value={value}
          onChange={(e) => onChange(e.target.value)}
          onBlur={onBlur}
          autoComplete={autoComplete}
          aria-invalid={error ? true : undefined}
          aria-describedby={[error ? errorId : null, showStrength && value ? strengthId : null]
            .filter(Boolean)
            .join(' ') || undefined}
        />
        <button
          type="button"
          className="password-toggle"
          onClick={() => setVisible((v) => !v)}
          aria-pressed={visible}
        >
          {visible ? '隱藏' : '顯示'}
        </button>
      </div>
      {showStrength && value && (
        <div className="password-strength" id={strengthId} aria-live="polite">
          <span className={`strength-bar strength-${strength.score}`} aria-hidden="true">
            <span style={{ width: `${(strength.score / 5) * 100}%` }} />
          </span>
          <span>密碼強度：{strength.label}</span>
        </div>
      )}
      {error && (
        <p className="field-error" id={errorId} role="alert">
          {error}
        </p>
      )}
    </div>
  )
}
