type DocumentApiFetch = (
  path: string,
  options: { method: 'POST', body: FormData }
) => Promise<unknown>

export function isDocumentUploadDisabled(file: File | null, loading: boolean) {
  return !file || loading
}

export function uploadCourseDocument(fetchApi: DocumentApiFetch, courseId: string, file: File) {
  const formData = new FormData()
  formData.append('file', file)

  return fetchApi(
    `/api/courses/${encodeURIComponent(courseId)}/documents`,
    { method: 'POST', body: formData }
  )
}
