"""The scenes of tools/scenes/list.txt on GitHub (.github/workflows/scenes.yml).
  scenes.py plan <times> <scene[:part] | group>...   what each machine plays, that many times each, as JSON for the workflow
  scenes.py play "<start>..." <folder>         plays on Linux, without a screen or a sound device; the verdicts and the logs go to that folder
  scenes.py starts <scene[:part]>...           the same scenes, in as few starts as they can share, a line each
  scenes.py cut <log> <folder>                 the log of a start of several scenes, in a file for each; says those that were played to their end
  scenes.py times <verdicts.json>              writes down how long each took (times.txt): that is what shares them out between the machines
  scenes.py judge <scene[:part]> <log> [exit]  the verdict on a log already there
  scenes.py table <plan> <folder>              one table of every verdict in that folder; exit code 1 if anything is wrong
MCU_ROUGH, in rough mode (Rough.java): a number, the same trouble for the same one, and the next one for "ship#2"; "any" draws one each time.
A start is one scene, or several played one after the other in the same game: "ship", "ship+guard:wear+iron".
"ship#2" is the second time it is played."""
import glob
import itertools
import json
import os
import pathlib
import random
import re
import shutil
import signal
import subprocess
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parents[2]
RUN = ROOT / 'build/run/clientGameTest'
DUO = ROOT / 'build/run/duo'
# Without what Gradle remembers of the start before: played twice in a row, a scene would be given the screen of the first time, closed since.
GAME = ['xvfb-run', '-a', '-s', '-screen 0 1920x1080x24', 'bash', './gradlew', 'runClientGameTest', '--console=plain', '--no-configuration-cache']
START = 240
TIMES = ROOT / 'tools/scenes/times.txt'
MACHINES = int(os.environ.get('MACHINES') or 20)  # at once, says GitHub: never more
STARTING = 45  # seconds for a game to start and to close: what two scenes that share it save
MARK = re.compile(r'^.*?(?:\[(\d\d):(\d\d):(\d\d)\])?.*?\[scene\] (begin|end) (\S+)\s*$', re.M)


def scenes():
    known = {}
    for line in (ROOT / 'tools/scenes/list.txt').read_text(encoding='utf-8').splitlines():
        cells = line.split('#')[0].split()
        if not cells:
            continue
        name, limit, checks, end, groups, extra = cells
        if name in known:
            sys.exit(f'{name} is twice in the list')
        known[name] = {'name': name, 'id': name.replace(':', '_'), 'groups': groups.split(','), 'local': 'local' in groups.split(','),
                       # Two players, other mods, a game that is stopped in the middle, or something left behind for good, said after it in the list.
                       'alone': name.startswith('duo:') or extra != '-' or end == 'enough' or 'alone' in groups.split(','), 'mods': [] if extra == '-' else extra.split(','),
                       'limit': 0 if limit == '-' else int(limit), 'checks': 0 if checks == '-' else int(checks), 'finished': end == 'finished', 'enough': end == 'enough',
                       'why': line.partition('#')[2].strip()}
    return known


def known_times():
    return {name: int(seconds) for name, seconds in (line.split() for line in TIMES.read_text(encoding='utf-8').splitlines())} if TIMES.exists() else {}


def split(unit):
    """The scene, and what its folder is called."""
    name, _, time_ = unit.partition('#')
    return name, name.replace(':', '_') + (f'_{time_}' if time_ else '')


def chosen(words):
    """Their names, and the starts asked for as such."""
    known, names, starts = scenes(), {}, []
    for word in words:
        together_ = word.split('+')
        for one in together_:
            # Some groups have the name of a scene: that scene alone is then written with a colon after it.
            group = [s for s in known.values() if not s['local'] and (one == 'all' or one in s['groups'])] if len(together_) == 1 else []
            if not group:
                scene = known.get(one.rstrip(':'))
                if not scene:
                    sys.exit(f'neither a scene nor a group of tools/scenes/list.txt: {one}')
                if scene['local']:
                    sys.exit(f'{one} stays local: {scene["why"]}')
                if len(together_) > 1 and scene['alone']:
                    sys.exit(f'{one} shares its game with no other: {scene["why"] or "two players, other mods, or stopped in the middle"}')
                group = [scene]
            if len(together_) == 1:
                names.update({s['name']: s for s in group})
        if len(together_) > 1:
            starts.append([one.rstrip(':') for one in together_])
    if not names and not starts:
        sys.exit('nothing to play')
    return list(names.values()), starts


def plan(times, words):
    """A machine for each as long as there are enough of them. Beyond, scenes share machines, and those that can share a game as well."""
    known, (alone, asked) = scenes(), chosen(words)
    again = lambda name, n: name + (f'#{n + 1}' if times > 1 else '')
    machines = [[[again(name, n) for name in start]] for start in asked for n in range(times)]
    units = [(s, again(s['name'], n)) for s in alone for n in range(times)]
    if len(units) + len(machines) <= MACHINES:
        machines += [[[unit]] for _, unit in units]
    else:
        took = known_times()
        long = lambda s: took.get(s['name'], s['limit'] // 3)
        free = [{'load': 0, 'apart': [], 'shared': []} for _ in range(max(MACHINES - len(machines), 1))]
        for s, unit in sorted(units, key=lambda u: -long(u[0])):  # the longest first, each to the machine that has the least to do
            cost = lambda m: long(s) - (STARTING if m['shared'] and not s['alone'] else 0)
            m = min(free, key=lambda m: m['load'] + cost(m))
            m['load'] += max(cost(m), 5)
            m['apart' if s['alone'] else 'shared'].append(unit)
        machines += [([m['shared']] if m['shared'] else []) + [[unit] for unit in m['apart']] for m in free]
    planned = []
    for n, starts in enumerate(machines, 1):
        played = [known[split(unit)[0]] for start in starts for unit in start]
        single = len(played) == 1
        # Twice the limit: a machine may stumble. With many scenes it will not at each of them.
        minutes = sum(patience(s, os.environ.get('MCU_ROUGH') or None) for s in played) * (2 if single else 1) // 60 + (12 if any(s['name'].startswith('duo:') for s in played) else 6 if single else 12)
        name = ' '.join('+'.join(start) for start in starts)
        planned.append({'name': name, 'title': name.replace('#', ' ') + (f'/{times}' if times > 1 else '') if single else f'machine {n}: {len(played)} scenes', 'id': split(name)[1] if single else f'machine_{n}', 'minutes': min(minutes, 350)})
    return planned


def made(log):
    """Its checks. Silence says that it is muted at every start: a proof of nothing."""
    return [(verdict, what) for verdict, what in re.findall(r'\[check\] (ok|FAIL) ?(.*)', log) if (verdict, what[:13]) != ('ok', 'muted, volume')]


def rough(unit):
    """The number of its trouble, None when there is to be none."""
    asked = os.environ.get('MCU_ROUGH', '')
    if not asked:
        return None
    return random.randrange(1, 100000) if asked == 'any' else int(asked) + int(unit.partition('#')[2] or 1) - 1


def judge(scene, log, code, seconds):
    said = made(log)
    good = [what for verdict, what in said if verdict == 'ok']
    bad = [what.strip() for verdict, what in said if verdict == 'FAIL']
    wrong = [f'FAIL {what}' for what in bad]
    if code == 124:
        wrong.append(f'not over after {scene["limit"]} s; last seen: {said[-1][1].strip() if said else "no check"}')
    elif code == 125:
        wrong.append(f'no game after {START} s: ' + (re.findall(r'^Caused by: .*|^\S*Exception: .*', log, re.M) or ['see the log'])[0])
    elif code:
        cause = [c for c in re.findall(r'^.*?((?:Caused by: |java\.lang\.AssertionError).*)$', log, re.M) if 'flite' not in c]  # that is the narrator of the game
        wrong.append(f'the game or its start went wrong (exit code {code}): {(cause or ["see the log"])[-1].strip()}')
    if not good:
        wrong.append('not a single check')
    elif len(good) + len(bad) < scene['checks']:
        wrong.append(f'only {len(good) + len(bad)} checks, there are {scene["checks"]}')
    finished = bool(re.search(r'\[check\] finished, \d+ failure', log))
    if scene['finished'] and not finished:
        wrong.append('ended early: it never said that it was finished')
    return {'name': scene['name'], 'ok': len(good), 'failures': len(bad), 'seconds': seconds, 'finished': finished, 'code': code, 'wrong': [w[:300] for w in wrong]}


def run(command, limits, env, log, enough=0):
    """Its exit code, 124 when it took too long, 125 when there is still no game after a while; nothing it started is left behind.
    limits: the seconds each of its scenes may take, the start of the game goes with the first. enough: over as soon as that many checks were made."""
    with open(log, 'w', encoding='utf-8') as out:
        process = subprocess.Popen(command, cwd=ROOT, env=env, stdin=subprocess.DEVNULL, stdout=out, stderr=subprocess.STDOUT, start_new_session=True)
        try:
            now, since = 0, 0
            for past in itertools.count():
                try:
                    return process.wait(1)
                except subprocess.TimeoutExpired:
                    pass
                if past - since >= limits[now]:
                    threads(log.with_name('threads.txt'))
                    return 124
                if past % 10 or not enough and len(limits) == 1 and past != START:
                    continue
                said = log.read_text(encoding='utf-8', errors='replace')
                # Silence speaks as soon as the game is there. Without a window it would wait for ever, with a message nobody can close.
                if past == START and 'Loading Minecraft' in said and '[check]' not in said:
                    return 125
                if enough and len(made(said)) >= enough:
                    return 0
                begun = min(sum(mark[3] == 'begin' for mark in MARK.findall(said)), len(limits)) - 1
                if begun > now:
                    now, since = begun, past
        finally:
            try:
                os.killpg(process.pid, signal.SIGTERM)
                time.sleep(3)
                os.killpg(process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass


def threads(file):
    """What a game that does not end is waiting for."""
    try:
        with open(file, 'w', encoding='utf-8') as out:
            for game in subprocess.run(['jcmd', '-l'], stdout=subprocess.PIPE, encoding='utf-8', timeout=30).stdout.splitlines():
                if 'gradle' in game.lower() or 'jcmd' in game.lower():
                    continue
                print(game, file=out, flush=True)
                subprocess.run(['jcmd', game.split()[0], 'Thread.print', '-l'], stdout=out, stderr=subprocess.STDOUT, timeout=30)
    except (OSError, subprocess.TimeoutExpired) as e:
        print(f'its threads cannot be read: {e}', flush=True)


def stumbled(verdict, folder):
    """The machine, not the game: nothing was checked yet, and the game never started, never got a window, or a library of the system fell. What is
    wrong or not after that is for the scene to say, once and for all."""
    if verdict['ok'] or verdict['failures'] or not verdict['wrong']:
        return False
    said = ''.join(f.read_text(encoding='utf-8', errors='replace') for f in folder.glob('*.log'))
    return 'Loading Minecraft' not in said or verdict['code'] == 125 or bool(list(folder.glob('hs_err_*')))


def play(job, folder):
    """The verdicts of a machine."""
    starts, folder, verdicts = [start.split('+') for start in job.split()], pathlib.Path(folder), []
    single = len(starts) == 1 and len(starts[0]) == 1
    for left in starts:
        while left:
            done = several(left, folder) if len(left) > 1 else []
            if not done:  # there is one left, or the game never came to its first scene: that one has its say alone
                own = folder if single else folder / split(left[0])[1]
                done = [alone(left[0], own)]
                if len(left) > 1:
                    done[0].setdefault('stumbled', 'the game that it shares with others never came to it')
                    (own / 'verdict.json').write_text(json.dumps(done[0]), encoding='utf-8')
            for verdict in done:
                print(line(verdict), flush=True)
            verdicts += done
            left = left[len(done):]
    return verdicts


def cut(log):
    """What each of the scenes of a start said: its name, its part of the log, whether it came to its end, how many seconds it took."""
    marks, pieces = list(MARK.finditer(log)), []
    clock = lambda mark: int(mark[1] or 0) * 3600 + int(mark[2] or 0) * 60 + int(mark[3] or 0)
    begun = [mark for mark in marks if mark[4] == 'begin']
    for n, mark in enumerate(begun):
        until = begun[n + 1].start() if n + 1 < len(begun) else len(log)
        end = next((e for e in marks if e[4] == 'end' and mark.start() < e.start() < until), None)
        pieces.append((mark[5], log[mark.start():until], bool(end), (clock(end) - clock(mark)) % 86400 if end else 0))
    return pieces


def several(units, folder):
    """The verdicts of those it came to, in one start of the game: the last of them is to blame for the way it ended, and the others are played again."""
    known = scenes()
    names, trouble = [split(unit)[0] for unit in units], rough(units[0])
    folder.mkdir(parents=True, exist_ok=True)
    shutil.rmtree(RUN, ignore_errors=True)
    log, begin = folder / 'start.log', time.time()
    code = run(GAME, [patience(known[name], trouble) for name in names], surroundings(','.join(names), '', trouble), log)
    pieces, verdicts = cut(log.read_text(encoding='utf-8', errors='replace')), []
    for n, (unit, (name, said, over, seconds)) in enumerate(zip(units, pieces)):
        last, own = n == len(pieces) - 1, folder / split(unit)[1]
        own.mkdir()
        (own / 'game.log').write_text(said, encoding='utf-8')
        verdict = judge(known[name], said, code if last else 0, seconds if over else max(0, round(time.time() - begin) - sum(v['seconds'] for v in verdicts)))
        verdict.update(id=own.name, shared=True, after=names[:n], **({'rough': trouble} if trouble is not None else {}))
        if last and not over and not verdict['wrong']:
            verdict['wrong'].append('the game closed before its end')
        if last:
            reports(own)
        keep(verdict, own, f'build/run/**/screenshots/{split(name)[1]}/*.png' if over else 'build/run/**/screenshots/*.png')
        verdicts.append(verdict)
    if verdicts and not verdicts[-1]['wrong'] and len(verdicts) < len(units):
        verdicts[-1]['wrong'].append('the game closed after it, before the next scene')
        keep(verdicts[-1], own, 'build/run/**/screenshots/*.png')
    log.rename(folder / f'start_{split(units[0])[1]}.log')
    return verdicts


def alone(unit, folder):
    """Its verdict. A machine that stumbles before the first check gets one more try, and the table says so."""
    name = split(unit)[0]
    trouble = rough(unit)
    verdict = once(name, folder, trouble)
    if stumbled(verdict, folder):
        print(f'the machine stumbled, once more: {verdict["wrong"][0]}', flush=True)
        first = folder.with_name(folder.name + '_first')
        folder.rename(first)
        again = once(name, folder, trouble)
        again['stumbled'] = verdict['wrong'][0]
        first.rename(folder / 'first')
        (folder / 'first/verdict.json').rename(folder / 'first/stumbled.json')
        verdict = again
    verdict['id'] = split(unit)[1]
    if trouble is not None:
        verdict['rough'] = trouble
    (folder / 'verdict.json').write_text(json.dumps(verdict), encoding='utf-8')
    return verdict


def patience(scene, trouble):
    return scene['limit'] * (1 if trouble is None else 3) // (1 if trouble is None else 2)


def surroundings(showcase, part, trouble):
    # Mesa draws on the processor. With Vulkan: the OpenGL of a screen without a graphics card has no surface the game accepts.
    env = dict(os.environ, ALSOFT_DRIVERS='null', MCU_GRAPHICS='vulkan', MCU_SHOWCASE=showcase, MCU_PART=part, MCU_ROUGH='' if trouble is None else str(trouble))
    env.pop('CI', None)  # Loom would open a smaller screen of its own
    return env


def reports(folder):
    for report in glob.glob(str(ROOT / 'build/run/**/crash-reports/*'), recursive=True) + glob.glob(str(ROOT / 'build/run/**/hs_err_*.log'), recursive=True):
        shutil.copy(report, folder)


def keep(verdict, folder, pictures):
    """Its verdict, and what it looked like if anything is wrong."""
    (folder / 'verdict.json').write_text(json.dumps(verdict), encoding='utf-8')
    for picture in glob.glob(str(ROOT / pictures), recursive=True) if verdict['wrong'] else []:
        (folder / 'pictures').mkdir(exist_ok=True)
        shutil.copy(picture, folder / 'pictures')


def once(name, folder, trouble):
    scene = scenes()[name]
    limit = patience(scene, trouble)
    folder.mkdir(parents=True, exist_ok=True)
    showcase, _, part = name.partition(':')
    env = surroundings(showcase, part, trouble)
    if scene['mods']:
        jars = [j for mod in scene['mods'] for j in glob.glob(os.path.expanduser(f'~/.gradle/caches/modules-2/files-2.1/maven.modrinth/{mod}/*/*/*.jar'))]
        if not jars:
            sys.exit(f'{name}: no jar of {scene["mods"]}')
        env['MCU_EXTRA_MODS'] = os.pathsep.join(jars)
    for left in (RUN, DUO):
        shutil.rmtree(left, ignore_errors=True)
    log, start = folder / 'game.log', time.time()
    if showcase == 'duo':
        code = run(['bash', 'tools/duo/run.sh', '0.075', part], [limit + 400], dict(env, DUO_LIMIT=str(limit), DUO_SCREENS='1'), log)
        # It also ends badly for a check that failed; what the two games said when they closed is what counts here.
        closed = re.search(r'^exit codes: tony (\d+), steve (\d+)', log.read_text(encoding='utf-8', errors='replace'), re.M)
        code = max(map(int, closed.groups())) if closed else code or 1
        said = ''.join((DUO / f'{who}.log').read_text(encoding='utf-8', errors='replace') for who in ('tony', 'steve') if (DUO / f'{who}.log').exists())
        for who in ('tony', 'steve', 'server'):
            if (DUO / f'{who}.log').exists():
                shutil.copy(DUO / f'{who}.log', folder)
    else:
        code = run(GAME, [limit], env, log, scene['checks'] if scene['enough'] else 0)
        said = log.read_text(encoding='utf-8', errors='replace')
    verdict = judge(scene, said, code, round(time.time() - start))
    reports(folder)
    keep(verdict, folder, 'build/run/**/screenshots/**/*.png')
    return verdict


def line(verdict):
    state = 'FAIL' if verdict['wrong'] else 'ok  '
    runs = f' {verdict["passes"]:>2}/{verdict["runs"]}' if verdict.get('runs', 1) > 1 else ''
    lines = [f'{state}{runs} {verdict["name"]:<26} {verdict["ok"]:>4} ok {verdict["failures"]:>3} wrong {verdict["seconds"]:>5} s']
    where = [f'       its log: scene-{w}' + (f', after {", ".join(a)}' if a else '') for w, a in verdict.get('where', [])]
    hard = [f'       MCU_ROUGH that make it fail: {", ".join(map(str, verdict["hard"]))}'] if verdict.get('hard') else []
    return '\n'.join(lines + ['       ' + w for w in verdict['wrong']] + where + hard + ['       started twice, the machine stumbled: ' + s for s in verdict.get('stumbles', [])])


def together(name, verdicts):
    """What one scene did, played once or several times: the slowest of its times, all that went wrong."""
    wrong = {}
    for v in verdicts:
        for w in v['wrong']:
            wrong[w] = wrong.get(w, 0) + 1
    return {'name': name, 'ok': min(v['ok'] for v in verdicts), 'failures': max(v['failures'] for v in verdicts), 'seconds': max(v['seconds'] for v in verdicts), 'spent': sum(v['seconds'] for v in verdicts),
            'rough': any('rough' in v for v in verdicts), 'hard': sorted(v['rough'] for v in verdicts if 'rough' in v and v['wrong']),
            'runs': len(verdicts), 'passes': sum(not v['wrong'] for v in verdicts), 'wrong': [w if len(verdicts) == 1 else f'{n} x {w}' for w, n in wrong.items()], 'stumbles': [v['stumbled'] for v in verdicts if 'stumbled' in v], 'shared': all(v.get('shared') for v in verdicts), 'where': [(v['where'], v.get('after')) for v in verdicts if 'where' in v and v['wrong']]}


def table(plan_file, folder, *_):
    """Writes table.txt, and the summary of the run on GitHub."""
    jobs = json.loads(pathlib.Path(plan_file).read_text(encoding='utf-8'))
    found = {verdict['id']: verdict for verdict in (json.loads(file.read_text(encoding='utf-8')) for file in pathlib.Path(folder).rglob('verdict.json'))}
    missing = {'ok': 0, 'failures': 0, 'seconds': 0, 'wrong': ['no verdict: its machine was stopped before the end']}
    tries = {}
    for job in jobs:
        for name, id_ in map(split, re.split('[ +]', job['name'])):
            verdict = dict(found.get(id_, missing))
            if id_ != job['id']:
                verdict['where'] = f'{job["id"]}/{id_}'
            tries.setdefault(name, []).append(verdict)
    all_of_them = [together(name, verdicts) for name, verdicts in tries.items()]
    wrong = [v for v in all_of_them if v['wrong']]
    total = f'{len(all_of_them) - len(wrong)} of {len(all_of_them)} scenes pass, {sum(v["ok"] for v in all_of_them)} checks, {sum(v["spent"] for v in all_of_them) // 60} minutes of play'
    ordered = wrong + sorted((v for v in all_of_them if not v['wrong']), key=lambda v: v['name'])
    pathlib.Path('table.txt').write_text('\n'.join([line(v) for v in ordered] + [total]) + '\n', encoding='utf-8')
    pathlib.Path('verdicts.json').write_text(json.dumps(all_of_them), encoding='utf-8')
    cell = lambda text: text.replace('|', '\\|').replace('<', '&lt;')
    rows = [f'| {"**FAIL**" if v["wrong"] else "ok"} | {v["name"]} | {v["passes"]}/{v["runs"]} | {v["ok"]} | {v["failures"]} | {v["seconds"]} s | {cell((v["wrong"] + ["started twice, the machine stumbled: " + s for s in v["stumbles"]] + [""])[0])} |' for v in ordered]
    with open(os.environ.get('GITHUB_STEP_SUMMARY', os.devnull), 'a', encoding='utf-8') as summary:
        summary.write('\n'.join([f'**{total}**', '', '| | Scene | Passes | ok | Failures | Time | What went wrong first |', '|---|---|--:|--:|--:|--:|---|'] + rows) + '\n')
    return pathlib.Path('table.txt').read_text(encoding='utf-8'), bool(wrong)


if __name__ == '__main__':
    what, rest = (sys.argv + [''])[1], sys.argv[2:]
    sys.stdout.reconfigure(encoding='utf-8')
    if what == 'plan':
        print(json.dumps(plan(int(rest[0]), ' '.join(rest[1:]).split())))
    elif what == 'play':
        sys.exit(1 if any(verdict['wrong'] for verdict in play(*rest)) else 0)
    elif what == 'starts':
        known, shared = scenes(), []
        for name in rest:
            # One that is not in the list, or that stays here, is played as it always was.
            if name in known and not known[name]['alone'] and not known[name]['local']:
                shared.append(name)
            else:
                print(name)
        if shared:
            print('+'.join(shared))
    elif what == 'cut':
        for name, said, over, seconds in cut(pathlib.Path(rest[0]).read_text(encoding='utf-8', errors='replace')):
            (pathlib.Path(rest[1]) / (split(name)[1] + '.log')).write_text(said, encoding='utf-8')
            print(name, 'over' if over else 'cut short', seconds)
    elif what == 'times':
        took = known_times()
        took.update({v['name']: v['seconds'] + (STARTING if v.get('shared') else 0) for v in json.loads(pathlib.Path(rest[0]).read_text(encoding='utf-8')) if v['seconds'] and not v.get('rough')})
        with open(TIMES, 'w', encoding='utf-8', newline='\n') as file:
            file.writelines(f'{name} {took[name]}\n' for name in scenes() if name in took)
    elif what == 'judge':
        done = judge(scenes()[rest[0]], pathlib.Path(rest[1]).read_text(encoding='utf-8', errors='replace'), int(rest[2]) if len(rest) > 2 else 0, 0)
        print(line(done))
        sys.exit(1 if done['wrong'] else 0)
    elif what == 'table':
        text, failed = table(*rest)
        print(text, end='')
        sys.exit(1 if failed else 0)
    else:
        sys.exit(__doc__)
