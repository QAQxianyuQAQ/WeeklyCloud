import { describe, expect, it } from 'vitest'
import { renderMarkdown } from './markdown'

describe('renderMarkdown', () => {
  it('renders the supported markdown subset', () => {
    expect(renderMarkdown('## 标题\n\n**重点**')).toContain('<h2>标题</h2>')
    expect(renderMarkdown('## 标题\n\n**重点**')).toContain('<strong>重点</strong>')
  })

  it('does not allow raw HTML or unsafe links', () => {
    const html = renderMarkdown('<script>alert(1)</script>\n[jump](javascript:alert(1))')
    expect(html).not.toContain('<script')
    expect(html).not.toContain('href="javascript:')
  })
})
