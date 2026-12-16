import { describe, expect, it, vi } from 'vitest'
import { formatDocumentName, isDocumentUploadDisabled, uploadCourseDocument } from '~/utils/courseDocuments'

it('hides only the final PDF extension in document labels', () => {
  expect(formatDocumentName('lecture.pdf')).toBe('lecture')
  expect(formatDocumentName('lecture.pdf.notes.PDF')).toBe('lecture.pdf.notes')
  expect(formatDocumentName('lecture')).toBe('lecture')
})

describe('course document upload', () => {
  it('disables the upload button until a file is selected or dropped', () => {
    const file = new File(['PDF content'], 'lecture.pdf', { type: 'application/pdf' })

    expect(isDocumentUploadDisabled(null, false)).toBe(true)
    expect(isDocumentUploadDisabled(file, false)).toBe(false)
    expect(isDocumentUploadDisabled(file, true)).toBe(true)
  })

  it('uploads the selected PDF to its course using multipart field "file"', async () => {
    const fetchApi = vi.fn<Parameters<typeof uploadCourseDocument>[0]>().mockResolvedValue({ id: 8 })
    const file = new File(['PDF content'], 'lecture.pdf', { type: 'application/pdf' })

    await uploadCourseDocument(fetchApi, 'course/42', file)

    expect(fetchApi).toHaveBeenCalledTimes(1)
    const [path, options] = fetchApi.mock.lastCall ?? []
    expect(path).toBe('/api/courses/course%2F42/documents')
    expect(options?.method).toBe('POST')
    expect(options?.body).toBeInstanceOf(FormData)
    expect(options?.body.get('file')).toBe(file)
  })
})
