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

const schema=z.object({email:z.string().email('Enter a valid email'),password:z.string().min(8,'Password must be at least 8 characters'),fullName:z.string().min(1,'Full name is required')})
type FormData=z.infer<typeof schema>
export function RegisterPage(){
 const {register:registerAuth}=useAuth(); const navigate=useNavigate(); const [submitting,setSubmitting]=useState(false)
 const {register,handleSubmit,setError,formState:{errors}}=useForm<FormData>({resolver:zodResolver(schema)})
 const submit=async(data:FormData)=>{setSubmitting(true);try{await registerAuth(data);navigate('/dashboard')}catch(e){const apiError=e as {code?:string;message?:string};const err=e instanceof ApiError?e:new ApiError(apiError.message||'Registration failed',apiError.code||'INTERNAL_ERROR');if(err.code==='EMAIL_EXISTS')setError('email',{message:err.message});else setError('root',{message:err.message});toast.error(err.message)}finally{setSubmitting(false)}}
 return <div className="flex min-h-screen items-center justify-center bg-slate-950 p-4"><div className="w-full max-w-md rounded-lg border border-slate-700 bg-slate-900 p-6">
  <h1 className="mb-6 text-2xl font-semibold">Create account</h1>
  <form onSubmit={handleSubmit(submit)} className="space-y-4">
   <Input id="fullName" label="Full name" error={errors.fullName?.message} {...register('fullName')} />
   <Input id="email" label="Email" type="email" error={errors.email?.message} {...register('email')} />
   <Input id="password" label="Password" type="password" error={errors.password?.message} {...register('password')} />
   {errors.root&&<p className="text-sm text-red-400">{errors.root.message}</p>}
   <Button type="submit" loading={submitting} className="w-full">Create account</Button>
  </form><p className="mt-5 text-center text-sm text-slate-400">Already have an account? <Link className="text-blue-400 hover:underline" to="/login">Sign in</Link></p>
 </div></div>
}
