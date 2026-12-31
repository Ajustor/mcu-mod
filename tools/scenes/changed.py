"""Which scenes a change concerns: tools/scenes/paths.txt, and what the classes of the scenes say themselves.
  changed.py since <commit> [head]   their names on one line, "none" if nothing is to be played; why, on the error output and in the summary of the run
  changed.py base <branch> [commit]  the last commit before that one, on that branch, whose run was green; without any, where the branch left master
  changed.py check [commit]          whether every folder, line and scene has its place in paths.txt, and whether no line of a scene changed since that
                                     commit (since master without one) lets a number of ticks go by, then looks once; exit code 1 if not"""
import fnmatch
import os
import pathlib
import re
import subprocess
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import scenes as played  # noqa: E402

ROOT = played.ROOT
TESTS = 'src/gametest/java/com/mcumod/gametest/'
START = 'McuShowcaseClientGameTest'
SAME = {'HeroScenes', 'DuoScenes', 'DuoServer', START}  # named by, or naming, nearly everything: paths.txt speaks for them


def git(*words):
    return subprocess.run(['git', '-c', 'core.quotepath=off', *words], cwd=ROOT, check=True, stdout=subprocess.PIPE, encoding='utf-8').stdout


def rules():
    """The lines, in order: (path, words); and the sets."""
    lines, sets = [], {}
    for line in (ROOT / 'tools/scenes/paths.txt').read_text(encoding='utf-8').splitlines():
        cells = line.split('#')[0].split()
        if not cells:
            continue
        if cells[0].startswith('@'):
            sets.setdefault(cells[0][1:], []).extend(cells[1:])
        else:
            lines.append((cells[0], cells[1:]))
    return lines, sets


def meant(words, known, sets):
    """The scenes behind these words."""
    names = set()
    for word in words:
        if word in ('nothing', 'compile'):
            continue
        if word in sets:
            names |= meant(sets[word], known, sets)
            continue
        found = {s['name'] for s in known.values() if not s['local'] and (word == 'all' or word in s['groups'] or fnmatch.fnmatchcase(s['name'], word.rstrip(':')))}
        if not found:
            sys.exit(f'tools/scenes/paths.txt: no scene, group or set is called {word}')
        names |= found
    return names


def classes(known):
    """Each class of scenes, and the scenes it plays: as the class that starts them all says."""
    source = (ROOT / TESTS / f'{START}.java').read_text(encoding='utf-8')
    source = source[source.index('void runTest('):source.index('private void suitsLineup(')]
    marks = [(m.start(), re.findall(r'"(\w+)"', m.group())) for m in re.finditer(r'"\w+"\.equals\(Played\.scene\(\)\)|Set\.of\([^)]*\)\.contains\(String\.valueOf\(Played\.scene\(\)', source)]
    plays = {}
    for (at, names), (end, _) in zip(marks, marks[1:] + [(len(source), None)]):
        for made in set(re.findall(r'\b(\w+(?:Scenes|Fights))\b', source[at:end])):
            plays.setdefault(made, set()).update(s['name'] for s in known.values() if not s['local'] and s['name'].split(':')[0] in names)
    # A class that only another one starts, which may be started by another one itself. In order: not every system lists files by name.
    others, left = sorted(f.stem for f in (ROOT / TESTS).glob('*Scenes.java')), sorted(plays)
    while left:
        name = left.pop(0)
        file = ROOT / TESTS / f'{name}.java'
        if name in SAME or not file.exists():
            continue
        text = file.read_text(encoding='utf-8')
        for other in others:
            if other not in plays and other not in SAME and re.search(rf'\b{other}\b', text):
                plays[other] = set(plays[name])
                left.append(other)
    return plays


def fitting(path, lines):
    return next(((glob, words) for glob, words in lines if fnmatch.fnmatchcase(path, glob)), None)


def concerned(paths, known):
    """Each scene and why it is played; what each path was good for; whether there is anything to compile."""
    lines, sets = rules()
    plays = classes(known)
    texts = {name: (ROOT / TESTS / f'{name}.java').read_text(encoding='utf-8') for name in plays if name not in SAME and (ROOT / TESTS / f'{name}.java').exists()}
    why, said, compiles = {}, [], False
    for path in paths:
        line = fitting(path, lines)
        glob, words = line or ('no line of paths.txt', ['all'])
        names = meant(words, known, sets)
        compiles |= words != ['nothing']
        name = pathlib.PurePosixPath(path).stem
        if path.endswith('.java'):
            if path.startswith(TESTS):
                names |= plays.get(name, set()) if name not in SAME else set()
            # A test of its own says best what a class is for.
            for other, text in texts.items():
                if path.startswith(('src/main/java/', 'src/client/java/')) and re.search(rf'\b{name}\b', text):
                    names |= plays[other]
        said.append((path, ' '.join(words) if line else 'fits no line: everything', len(names)))
        for one in names:
            why.setdefault(one, []).append(path)
    return why, said, compiles


def since(base, head):
    paths = [p for p in git('diff', '--name-only', '--no-renames', base, head).splitlines() if p]
    known = played.scenes()
    why, said, compiles = concerned(paths, known)
    here = [s for s in known.values() if not s['local']]
    out = [f'{len(paths)} files changed since {git("rev-parse", "--short", base).strip()}: {len(why)} of {len(here)} scenes' + ('' if why else ', only the unit tests' if compiles else ', nothing to play or to compile')]
    out += ['', '| Changed | Plays | Scenes |', '|---|---|--:|'] + [f'| {p} | {w} | {n} |' for p, w, n in said[:200]]
    if why:
        out += ['', '| Scene | Because of |', '|---|---|']
        for name in (s['name'] for s in here if s['name'] in why):
            more = f' and {len(why[name]) - 1} more' if len(why[name]) > 1 else ''
            out.append(f'| {name} | {pathlib.PurePosixPath(why[name][0]).name}{more} |')
        left = [s['name'] for s in here if s['name'] not in why]
        out += ['', 'Left out: ' + (' '.join(left) or 'none')]
    return why, compiles, '\n'.join(out) + '\n'


def own(base, head):
    """The scenes that are new in the list, or whose own class has changed: they are not proven yet."""
    known = played.scenes()
    plays = classes(known)
    names = set()
    for path in git('diff', '--name-only', '--no-renames', base, head, '--', f'{TESTS}*.java').splitlines():
        name = pathlib.PurePosixPath(path).stem
        names |= plays.get(name, set()) if name not in SAME else set()
    for line in git('diff', '--unified=0', '--no-color', '--no-ext-diff', base, head, '--', 'tools/scenes/list.txt').splitlines():
        if re.match(r'\+\w', line):
            names.add(line[1:].split()[0])
    return sorted(n for n in names if n in known and not known[n]['local'])


def said(names):
    """With a colon, that is the scene and not the group that has its name."""
    return ' '.join(f'{n}:' if ':' not in n else n for n in sorted(names))


def base(branch, head):
    """Asks GitHub, with gh. A scene that failed is played again until it passes: only a green run moves this commit."""
    asked = subprocess.run(['gh', 'api', f'repos/{os.environ.get("GITHUB_REPOSITORY", "{owner}/{repo}")}/actions/workflows/changes.yml/runs?branch={branch}&event=push&status=success&per_page=50',
                            '-q', '.workflow_runs[].head_sha'], cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.PIPE, encoding='utf-8')
    if asked.returncode:
        print(f'no run to be found: {asked.stderr.strip()}', file=sys.stderr)
    for commit in asked.stdout.split() if not asked.returncode else []:
        if not subprocess.run(['git', 'merge-base', '--is-ancestor', commit, head], cwd=ROOT, stderr=subprocess.DEVNULL).returncode:
            return commit
    return git('merge-base', 'origin/master', head).strip()


def check():
    known, wrong = played.scenes(), []
    lines, sets = rules()
    files = git('ls-files', '--cached', '--others', '--exclude-standard').splitlines()
    used = {}
    for path in files:
        line = fitting(path, lines)
        if line:
            used[line[0]] = path
        else:
            wrong.append(f'fits no line: {path}')
    wrong += [f'fits no file: {glob}' for glob, _ in lines if glob not in used]
    reached = set()
    for glob, words in lines:
        names = meant(words, known, sets)
        if 'all' not in words:
            reached |= names
    plays = classes(known)
    wrong += [f'no line leads to it but those that play everything: {s["name"]}' for s in known.values() if not s['local'] and s['name'] not in reached]
    shared = {p for p, words in ((pathlib.PurePosixPath(f).stem, (fitting(f, lines) or ('', []))) for f in files if f.startswith(TESTS)) if words[0] != 'src/gametest/java/*'}
    wrong += [f'a class of scenes that plays nothing on GitHub, or that nobody starts: {f}' for f in files
              if f.startswith(TESTS) and pathlib.PurePosixPath(f).stem not in shared and not plays.get(pathlib.PurePosixPath(f).stem) and pathlib.PurePosixPath(f).stem not in PICTURES]
    return wrong


WAITS = re.compile(r'(?:ctx\.waitTicks|pause)\((\d+)\);\s*(?://.*)?$')
PATIENT = re.compile(r'\b(?:until|soon|within|does|attack|waitFor|holds?For)\(')
MEANT = re.compile(r'//.*\bon purpose: \w+')


def added(base):
    """The lines of the scenes that are new or changed since then: {path: numbers}. What is not committed yet counts."""
    lines, path = {}, None
    # Not the default algorithm: where much was added, it takes old lines that merely moved down for new ones.
    for line in git('diff', '--diff-algorithm=histogram', '--unified=0', '--no-color', '--no-ext-diff', base, '--', f'{TESTS}*.java').splitlines():
        if line.startswith('+++ '):
            path = line[6:]
        elif line.startswith('@@'):
            at, _, many = re.search(r'\+(\d+)(,(\d+))?', line).groups()
            lines.setdefault(path, set()).update(range(int(at), int(at) + int(many or 1)))
    return lines


def waits(text):
    """Where a check looks only once, right after a number of ticks: (line of the wait, line of the check, its text)."""
    lines, found = text.splitlines(), []
    for i, line in enumerate(lines):
        gone = WAITS.search(line)
        if not gone or int(gone[1]) < 2 or MEANT.search(line):
            continue
        at = next((k for k in range(i + 1, len(lines)) if lines[k].strip() and not lines[k].strip().startswith('//')), None)
        if at is None or not lines[at].strip().startswith('check('):
            continue
        end = next((k for k in range(at, len(lines)) if re.search(r'\);\s*(//.*)?$', lines[k])), at)
        if not PATIENT.search(' '.join(lines[at:end + 1])) and not MEANT.search(lines[at]):
            found.append((i + 1, at + 1, lines[at].strip()))
    return found


def hasty(base):
    """A state is waited for, not a number of ticks: a machine that is slower than the one it was written on sees it later."""
    return [f'{pathlib.PurePosixPath(path).name}:{wait}: a number of ticks, then one look; wait for what is checked (until, soon), or say why: // on purpose: ...   {what[:90]}'
            for path, new in added(base).items() if (ROOT / path).exists()
            for wait, look, what in waits((ROOT / path).read_text(encoding='utf-8')) if wait in new or look in new]


FEW = 12  # scenes that are played several times on a slow machine
PICTURES = {'GunScenes', 'LandscapeScenes', 'PortraitScenes'}  # only for pictures, on the author's computer


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    sys.stderr.reconfigure(encoding='utf-8')
    if sys.argv[1:2] == ['since'] and len(sys.argv) > 2:
        chosen, compiling, told = since(sys.argv[2], (sys.argv + ['HEAD'])[3])
        print(told, file=sys.stderr)
        with open(os.environ.get('GITHUB_STEP_SUMMARY', os.devnull), 'a', encoding='utf-8') as summary:
            summary.write(told)
        unproven = own(sys.argv[2], (sys.argv + ['HEAD'])[3])
        with open(os.environ.get('GITHUB_OUTPUT', os.devnull), 'a', encoding='utf-8') as output:
            # Many at once: that is a class of many scenes, or a merge, and each has been through it.
            output.write(f'compile={"true" if compiling else "false"}\nrough={said(unproven)}\ntimes={3 if len(unproven) <= FEW else 1}\n')
        if unproven:
            print(f'Also on a slow machine, new or changed themselves: {said(unproven)}', file=sys.stderr)
        print(said(chosen) or 'none')
    elif sys.argv[1:2] == ['base'] and len(sys.argv) > 2:
        print(base(sys.argv[2], (sys.argv + ['HEAD'])[3]))
    elif sys.argv[1:2] == ['check']:
        found = check() + hasty(sys.argv[2] if len(sys.argv) > 2 else git('merge-base', 'origin/master', 'HEAD').strip())
        print('\n'.join(found) or 'every folder, line and scene has its place, and waits for what it checks')
        sys.exit(1 if found else 0)
    else:
        sys.exit(__doc__)
