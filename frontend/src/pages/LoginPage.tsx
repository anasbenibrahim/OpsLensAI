import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Link, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { useAuth } from '@/contexts/AuthContext'
import { Input } from '@/components/ui/Input'
import { Button } from '@/components/ui/Button'
import { ApiError } from '@/api/axios'

const schema = z.object({ email: z.string().email('Enter a valid email'), password: z.string().min(8,'Password must be at least 8 characters') })
type FormData = z.infer<typeof schema>
export function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [submitting,setSubmitting]=useState(false)
  const { register,handleSubmit,setError,formState:{errors} }=useForm<FormData>({resolver:zodResolver(schema)})
  const submit = async (data:FormData) => {
    setSubmitting(true)
    try { await login(data); navigate('/dashboard') } catch(e) { const message=e instanceof ApiError ? e.message : 'Login failed'; setError('root',{message}); toast.error(message) } finally { setSubmitting(false) }
  }
  return <div className="min-h-screen flex items-center justify-center bg-slate-950 p-4">
    <div className="w-full max-w-md rounded-lg border border-slate-700 bg-slate-900 p-6">
      <h1 className="mb-6 text-2xl font-semibold">Sign in to OpsLens</h1>
      <form onSubmit={handleSubmit(submit)} className="space-y-4">
        <Input id="email" label="Email" type="email" autoComplete="email" error={errors.email?.message} {...register('email')} />
        <Input id="password" label="Password" type="password" autoComplete="current-password" error={errors.password?.message} {...register('password')} />
        {errors.root && <p className="text-sm text-red-400">{errors.root.message}</p>}
        <Button type="submit" loading={submitting} className="w-full">Sign in</Button>
      </form>
      <p className="mt-5 text-center text-sm text-slate-400">No account? <Link className="text-blue-400 hover:underline" to="/register">Create one</Link></p>
    </div>
  </div>
}
