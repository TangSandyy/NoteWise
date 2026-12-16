// Format an entry's date and time using the Austrian German locale.
export function formatEntryDate(value: string) {
  return new Intl.DateTimeFormat('de-AT', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit'
  }).format(new Date(value))
}
