type DocumentApiFetch = (
  path: string,
  options: { method: 'POST', body: FormData }
) => Promise<unknown>

export function isDocumentUploadDisabled(file: File | null, loading: boolean) {
  return !file || loading
}

// Send the file as multipart form data to the course's documents endpoint.
export function uploadCourseDocument(fetchApi: DocumentApiFetch, courseId: string, file: File) {
  const formData = new FormData()
  formData.append('file', file)

  return fetchApi(
    `/api/courses/${encodeURIComponent(courseId)}/documents`,
    { method: 'POST', body: formData }
  )
}
