#!/usr/bin/env bash
# Build every Magneetar research paper (pdflatex + bibtex).
set -euo pipefail
cd "$(dirname "$0")"

export SOURCE_DATE_EPOCH=1798732800   # 2026-12-31T00:00:00Z

for tex in paper*.tex; do
  base="${tex%.tex}"
  echo "== $base =="
  pdflatex -interaction=nonstopmode -halt-on-error "$tex" > "/tmp/${base}.1.log"
  if grep -q "\\\\citation" "${base}.aux"; then
    bibtex "$base" > "/tmp/${base}.bib.log" || { cat "/tmp/${base}.bib.log"; exit 1; }
  fi
  pdflatex -interaction=nonstopmode -halt-on-error "$tex" > "/tmp/${base}.2.log"
  pdflatex -interaction=nonstopmode -halt-on-error "$tex" > "/tmp/${base}.3.log"
  if grep -qi "undefined references\|There were undefined" "/tmp/${base}.3.log"; then
    echo "Undefined references in $base"; grep -i "undefined" "/tmp/${base}.3.log"; exit 1
  fi
  pages=$(pdfinfo "${base}.pdf" 2>/dev/null | awk '/^Pages:/{print $2}')
  echo "  -> ${base}.pdf (${pages:-?} pages)"
done

# Remove LaTeX intermediates from the source directory (keep PDFs).
rm -f ./*.aux ./*.bbl ./*.blg ./*.log ./*.out
echo "Done."
