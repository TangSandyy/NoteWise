export const courses = [
  { id: 'service-engineering', name: 'Service Engineering', icon: 'i-lucide-server' },
  { id: 'geographie', name: 'Geographie', icon: 'i-lucide-earth' },
  { id: 'mathematik', name: 'Mathematik', icon: 'i-lucide-chart-spline' }
]

export function formatEntryDate(value: string) {
  return new Intl.DateTimeFormat('de-AT', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit'
  }).format(new Date(value))
}
