#!/usr/bin/env python3
"""Enforce the adapted Wharnex implementation limits and domain placement."""
from pathlib import Path
from collections import Counter
import sys
root = Path(__file__).resolve().parents[2]
extensions = {'.go', '.ts', '.tsx', '.js', '.mjs', '.css', '.html', '.py', '.sh', '.kt', '.kts', '.xml'}
ignored = {'node_modules', 'dist', '.runtime', 'testdata', '.git', 'test-results', 'playwright-report', 'build', '.gradle'}
counts = Counter()
errors = []
for path in root.rglob('*'):
    rel = path.relative_to(root)
    if ignored.intersection(rel.parts) or path.suffix not in extensions or not path.is_file():
        continue
    lines = len(path.read_text().splitlines())
    if lines > 200:
        errors.append(f'{rel}: {lines} lines (maximum 200)')
    counts[path.parent] += 1
    if rel.parts[:3] == ('services', 'frontend', 'src') and len(rel.parts) == 4 and path.name != 'main.tsx':
        errors.append(f'{rel}: missing named domain')
    if rel.parts[:3] == ('services', 'backend', 'internal') and len(rel.parts) == 4:
        errors.append(f'{rel}: missing named domain')
for directory, count in counts.items():
    if count > 20:
        errors.append(f'{directory.relative_to(root)}: {count} files (maximum 20)')
if errors:
    print('\n'.join(errors), file=sys.stderr)
    sys.exit(1)
print('File size and domain gates passed.')
