import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import type { Application, ApplicationRequest } from '@/types/application.types'
import { Input } from '@/components/ui/Input'
import { Button } from '@/components/ui/Button'

const schema=z.object({name:z.string().min(1,'Name is required'),healthUrl:z.string().url('Enter a valid URL'),description:z.string().optional()})
type FormData=z.infer<typeof schema>
export function ApplicationForm({application,onSubmit,onCancel}:{application?:Application|null;onSubmit:(data:ApplicationRequest)=>Promise<void>;onCancel:()=>void}) {
 const {register,handleSubmit,formState:{errors,isSubmitting}}=useForm<FormData>({resolver:zodResolver(schema),defaultValues:{name:application?.name||'',healthUrl:application?.healthUrl||'',description:application?.description||''}})
 return <form onSubmit={handleSubmit(async(data)=>onSubmit(data))} className="space-y-4">
  <Input id="name" label="Application name" error={errors.name?.message} {...register('name')} />
  <Input id="healthUrl" label="Health URL" type="url" placeholder="https://example.com/health" error={errors.healthUrl?.message} {...register('healthUrl')} />
  <div><label htmlFor="description" className="mb-1.5 block text-sm font-medium text-slate-300">Description</label><textarea id="description" rows={3} className="w-full rounded-md border border-slate-600 bg-slate-900 px-3 py-2 text-slate-100 outline-none focus:border-blue-500" {...register('description')} /></div>
  <div className="flex justify-end gap-2"><Button type="button" variant="secondary" onClick={onCancel}>Cancel</Button><Button type="submit" loading={isSubmitting}>{application?'Save changes':'Create application'}</Button></div>
 </form>
}
