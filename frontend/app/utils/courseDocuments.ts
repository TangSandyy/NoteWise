export interface CourseDocument {
  id: string | number
  fileName: string
  uploadedAt: string
}

type DocumentApiFetch = (
  path: string,
  options: { method: 'POST', body: FormData }
) => Promise<unknown>

export function courseDocumentsPath(courseId: string | number) {
  return `/api/courses/${encodeURIComponent(String(courseId))}/documents`
}

export function formatDocumentName(fileName: string) {
  return fileName.replace(/\.pdf$/i, '') || 'PDF-Dokument'
}

export function isDocumentUploadDisabled(file: File | null, loading: boolean) {
  return !file || loading
}

// Send the file as multipart form data to the course's documents endpoint.
export function uploadCourseDocument(fetchApi: DocumentApiFetch, courseId: string, file: File) {
  const formData = new FormData()
  formData.append('file', file)

  return fetchApi(
    courseDocumentsPath(courseId),
    { method: 'POST', body: formData }
  )
}
