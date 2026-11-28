// 노랑 경고 표지(차선 노랑 + 먹색 테두리). 흰 바탕에서도 3:1 이상으로 보입니다.
export function LaneWarnIcon({ className = "size-5", title }: { className?: string; title?: string }) {
  return (
    <svg viewBox="0 0 24 24" className={className} role={title ? "img" : undefined} aria-hidden={title ? undefined : true}>
      {title && <title>{title}</title>}
      <path d="M12 2.8 22.2 20.5H1.8L12 2.8Z" fill="#F5B700" stroke="#3A2E00" strokeWidth="1.6" strokeLinejoin="round" />
      <path d="M12 9.2v5.2" stroke="#3A2E00" strokeWidth="2" strokeLinecap="round" />
      <circle cx="12" cy="17.3" r="1.15" fill="#3A2E00" />
    </svg>
  );
}
