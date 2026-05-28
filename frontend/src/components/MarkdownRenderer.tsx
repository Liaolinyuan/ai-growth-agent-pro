import MarkdownIt from 'markdown-it';
import DOMPurify from 'dompurify';

const md = new MarkdownIt();

interface Props {
  content: string;
}

export default function MarkdownRenderer({ content }: Props) {
  const rawHtml = md.render(content);
  const cleanHtml = DOMPurify.sanitize(rawHtml);
  return (
    <div className="markdown-body" dangerouslySetInnerHTML={{ __html: cleanHtml }} />
  );
}
