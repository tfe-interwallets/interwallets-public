import { Search, SearchX, X } from "lucide-react";
import { useEffect, useId, useRef, type RefObject } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

export function MovementsSearch({
  query,
  expanded,
  inputRef,
  onQuery,
  onExpand,
  label = "Buscar movimientos",
  placeholder = "Buscar por concepto o referencia",
}: {
  query: string;
  expanded: boolean;
  inputRef: RefObject<HTMLInputElement | null>;
  onQuery: (value: string) => void;
  onExpand: (expanded: boolean) => void;
  label?: string;
  placeholder?: string;
}) {
  const fieldId = useId();
  const root = useRef<HTMLDivElement>(null);
  const trigger = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!expanded || query.trim()) return;

    function closeOnOutsideClick(event: MouseEvent) {
      if (!root.current || event.composedPath().includes(root.current)) return;
      root.current.dataset.instant = "false";
      if (query) onQuery("");
      onExpand(false);
    }

    document.addEventListener("click", closeOnOutsideClick, true);
    return () =>
      document.removeEventListener("click", closeOnOutsideClick, true);
  }, [expanded, onExpand, onQuery, query]);

  function close() {
    if (query) onQuery("");
    onExpand(false);
    requestAnimationFrame(() => trigger.current?.focus());
  }

  return (
    <div ref={root} className="MovementsSearch" data-expanded={expanded}>
      <Button
        ref={trigger}
        type="button"
        variant="ghost"
        size="icon"
        aria-label={label}
        aria-expanded={expanded}
        aria-controls={fieldId}
        className="MovementsSearch-trigger size-11 cursor-pointer rounded-full bg-secondary text-secondary-foreground hover:bg-accent md:size-10"
        tabIndex={expanded ? -1 : undefined}
        aria-hidden={expanded || undefined}
        onClick={(event) => {
          if (root.current)
            root.current.dataset.instant = String(event.detail === 0);
          onExpand(true);
          requestAnimationFrame(() => inputRef.current?.focus());
        }}
      >
        <Search aria-hidden="true" className="size-4" />
      </Button>
      <div
        id={fieldId}
        inert={!expanded}
        role="search"
        aria-label={label}
        className="MovementsSearch-field h-11 rounded-full bg-muted pr-1 pl-2.5 md:h-10"
      >
        <Search
          aria-hidden="true"
          className="size-4 shrink-0 text-muted-foreground"
        />
        <Input
          ref={inputRef}
          type="search"
          aria-label={label}
          placeholder={placeholder}
          value={query}
          onChange={(event) => onQuery(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === "Escape") {
              event.preventDefault();
              if (root.current) root.current.dataset.instant = "true";
              close();
            }
          }}
          className="h-full min-w-0 rounded-none border-none bg-transparent px-1 text-sm shadow-none placeholder:text-xs focus-visible:border-transparent focus-visible:ring-0 max-[22rem]:placeholder:text-[0.6875rem] md:px-1.5 md:placeholder:text-sm [&::-webkit-search-cancel-button]:hidden"
        />
        <Button
          type="button"
          variant="ghost"
          size="icon"
          aria-label={query ? "Borrar texto de búsqueda" : "Cerrar búsqueda"}
          className="h-9 w-8 shrink-0 cursor-pointer rounded-full md:size-8"
          onClick={(event) => {
            if (query) {
              onQuery("");
              inputRef.current?.focus();
            } else {
              if (root.current)
                root.current.dataset.instant = String(event.detail === 0);
              close();
            }
          }}
        >
          {query ? (
            <SearchX aria-hidden="true" className="size-3.5" />
          ) : (
            <X aria-hidden="true" className="size-3.5" />
          )}
        </Button>
      </div>
    </div>
  );
}
