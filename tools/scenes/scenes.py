"""The scenes of tools/scenes/list.txt on GitHub (.github/workflows/scenes.yml).
  scenes.py plan <times> <scene[:part] | group>...   what to play, that many times each, as JSON for the workflow
  scenes.py play <scene[:part]> <folder>       plays one on Linux, without a screen or a sound device; the verdict and the log go to that folder
  scenes.py judge <scene[:part]> <log> [exit]  the verdict on a log already there
  scenes.py table <plan> <folder> [prefix]     one table of every verdict in that folder; exit code 1 if anything is wrong"""
import glob
import json
import os
import pathlib
import re
import shutil
import signal
import subprocess
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parents[2]
RUN = ROOT / 'build/run/clientGameTest'
DUO = ROOT / 'build/run/duo'
START = 240
MOST = 256  # machines in one run, says GitHub


def scenes():
    known = {}
    for line in (ROOT / 'tools/scenes/list.txt').read_text(encoding='utf-8').splitlines():
        cells = line.split('#')[0].split()
        if not cells:
            continue
        name, limit, checks, end, groups, extra = cells
        if name in known:
            sys.exit(f'{name} is twice in the list')
        known[name] = {'name': name, 'id': name.replace(':', '_'), 'groups': groups.split(','), 'local': 'local' in groups.split(','), 'mods': [] if extra == '-' else extra.split(','),
                       'limit': 0 if limit == '-' else int(limit), 'checks': 0 if checks == '-' else int(checks), 'finished': end == 'finished', 'enough': end == 'enough',
                       'why': line.partition('#')[2].strip()}
    return known


def plan(times, words):
    known, chosen = scenes(), {}
    for word in words:
        # Some groups have the name of a scene: that scene alone is then written with a colon after it.
        group = [s for s in known.values() if not s['local'] and (word == 'all' or word in s['groups'])]
        if not group:
            scene = known.get(word.rstrip(':'))
            if not scene:
                sys.exit(f'neither a scene nor a group of tools/scenes/list.txt: {word}')
            if scene['local']:
                sys.exit(f'{word} stays local: {scene["why"]}')
            group = [scene]
        chosen.update({s['name']: s for s in group})
    if not chosen:
        sys.exit('nothing to play')
    if len(chosen) * times > MOST:
        sys.exit(f'{len(chosen)} scenes {times} times: more than {MOST}, start several runs')
    # The longest first: the last machine is then not left alone with one of them.
    return [{'name': s['name'], 'title': s['name'] + (f' {n + 1}/{times}' if times > 1 else ''), 'id': s['id'] + (f'_{n + 1}' if times > 1 else ''), 'minutes': 2 * s['limit'] // 60 + (12 if s['name'].startswith('duo:') else 6)}
            for s in sorted(chosen.values(), key=lambda s: -s['limit']) for n in range(times)]


def made(log):
    """Its checks. Silence says that it is muted at every start: a proof of nothing."""
    return [(verdict, what) for verdict, what in re.findall(r'\[check\] (ok|FAIL) ?(.*)', log) if (verdict, what[:13]) != ('ok', 'muted, volume')]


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


def run(command, limit, env, log, enough=0):
    """Its exit code, 124 when it took too long, 125 when there is still no game after a while; nothing it started is left behind.
    enough: over as soon as that many checks were made."""
    with open(log, 'w', encoding='utf-8') as out:
        process = subprocess.Popen(command, cwd=ROOT, env=env, stdin=subprocess.DEVNULL, stdout=out, stderr=subprocess.STDOUT, start_new_session=True)
        try:
            for past in range(limit):
                try:
                    return process.wait(1)
                except subprocess.TimeoutExpired:
                    pass
                if past % 10 or not enough and past != START:
                    continue
                said = log.read_text(encoding='utf-8', errors='replace')
                # Silence speaks as soon as the game is there. Without a window it would wait for ever, with a message nobody can close.
                if past == START and 'Loading Minecraft' in said and '[check]' not in said:
                    return 125
                if enough and len(made(said)) >= enough:
                    return 0
            return 124
        finally:
            try:
                os.killpg(process.pid, signal.SIGTERM)
                time.sleep(3)
                os.killpg(process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass


def stumbled(verdict, folder):
    """The machine, not the game: nothing was checked yet, and the game never started, never got a window, or a library of the system fell. What is
    wrong or not after that is for the scene to say, once and for all."""
    if verdict['ok'] or verdict['failures'] or not verdict['wrong']:
        return False
    said = ''.join(f.read_text(encoding='utf-8', errors='replace') for f in folder.glob('*.log'))
    return 'Loading Minecraft' not in said or verdict['code'] == 125 or bool(list(folder.glob('hs_err_*')))


def play(name, folder):
    """Its verdict. A machine that stumbles before the first check gets one more try, and the table says so."""
    folder = pathlib.Path(folder)
    verdict = once(name, folder)
    if stumbled(verdict, folder):
        print(f'the machine stumbled, once more: {verdict["wrong"][0]}', flush=True)
        folder.rename(folder.with_name('first'))
        again = once(name, folder)
        again['stumbled'] = verdict['wrong'][0]
        folder.with_name('first').rename(folder / 'first')
        (folder / 'first/verdict.json').rename(folder / 'first/stumbled.json')
        verdict = again
    (folder / 'verdict.json').write_text(json.dumps(verdict), encoding='utf-8')
    return verdict


def once(name, folder):
    scene = scenes()[name]
    folder.mkdir(parents=True, exist_ok=True)
    showcase, _, part = name.partition(':')
    # Mesa draws on the processor. With Vulkan: the OpenGL of a screen without a graphics card has no surface the game accepts.
    env = dict(os.environ, ALSOFT_DRIVERS='null', MCU_GRAPHICS='vulkan', MCU_SHOWCASE=showcase, MCU_PART=part)
    if scene['mods']:
        jars = [j for mod in scene['mods'] for j in glob.glob(os.path.expanduser(f'~/.gradle/caches/modules-2/files-2.1/maven.modrinth/{mod}/*/*/*.jar'))]
        if not jars:
            sys.exit(f'{name}: no jar of {scene["mods"]}')
        env['MCU_EXTRA_MODS'] = os.pathsep.join(jars)
    env.pop('CI', None)  # Loom would open a smaller screen of its own
    screen = ['xvfb-run', '-a', '-s', '-screen 0 1920x1080x24']
    for left in (RUN, DUO):
        shutil.rmtree(left, ignore_errors=True)
    log, start = folder / 'game.log', time.time()
    if showcase == 'duo':
        code = run(['bash', 'tools/duo/run.sh', '0.075', part], scene['limit'] + 400, dict(env, DUO_LIMIT=str(scene['limit']), DUO_SCREENS='1'), log)
        # It also ends badly for a check that failed; what the two games said when they closed is what counts here.
        closed = re.search(r'^exit codes: tony (\d+), steve (\d+)', log.read_text(encoding='utf-8', errors='replace'), re.M)
        code = max(map(int, closed.groups())) if closed else code or 1
        said = ''.join((DUO / f'{who}.log').read_text(encoding='utf-8', errors='replace') for who in ('tony', 'steve') if (DUO / f'{who}.log').exists())
        for who in ('tony', 'steve', 'server'):
            if (DUO / f'{who}.log').exists():
                shutil.copy(DUO / f'{who}.log', folder)
    else:
        code = run(screen + ['bash', './gradlew', 'runClientGameTest', '--console=plain'], scene['limit'], env, log, scene['checks'] if scene['enough'] else 0)
        said = log.read_text(encoding='utf-8', errors='replace')
    verdict = judge(scene, said, code, round(time.time() - start))
    (folder / 'verdict.json').write_text(json.dumps(verdict), encoding='utf-8')
    for report in glob.glob(str(ROOT / 'build/run/**/crash-reports/*'), recursive=True) + glob.glob(str(ROOT / 'build/run/**/hs_err_*.log'), recursive=True):
        shutil.copy(report, folder)
    if verdict['wrong']:
        for picture in glob.glob(str(ROOT / 'build/run/**/screenshots/**/*.png'), recursive=True):
            (folder / 'pictures').mkdir(exist_ok=True)
            shutil.copy(picture, folder / 'pictures')
    return verdict


def line(verdict):
    state = 'FAIL' if verdict['wrong'] else 'ok  '
    runs = f' {verdict["passes"]:>2}/{verdict["runs"]}' if verdict.get('runs', 1) > 1 else ''
    lines = [f'{state}{runs} {verdict["name"]:<26} {verdict["ok"]:>4} ok {verdict["failures"]:>3} wrong {verdict["seconds"]:>5} s']
    return '\n'.join(lines + ['       ' + w for w in verdict['wrong']] + ['       started twice, the machine stumbled: ' + s for s in verdict.get('stumbles', [])])


def together(name, verdicts):
    """What one scene did, played once or several times: the slowest of its times, all that went wrong."""
    wrong = {}
    for v in verdicts:
        for w in v['wrong']:
            wrong[w] = wrong.get(w, 0) + 1
    return {'name': name, 'ok': min(v['ok'] for v in verdicts), 'failures': max(v['failures'] for v in verdicts), 'seconds': max(v['seconds'] for v in verdicts), 'spent': sum(v['seconds'] for v in verdicts),
            'runs': len(verdicts), 'passes': sum(not v['wrong'] for v in verdicts), 'wrong': [w if len(verdicts) == 1 else f'{n} x {w}' for w, n in wrong.items()], 'stumbles': [v['stumbled'] for v in verdicts if 'stumbled' in v]}


def table(plan_file, folder, prefix=''):
    """Writes table.txt, and the summary of the run on GitHub."""
    planned = json.loads(pathlib.Path(plan_file).read_text(encoding='utf-8'))
    found = {}
    for file in pathlib.Path(folder).rglob('verdict.json'):
        verdict = json.loads(file.read_text(encoding='utf-8'))
        found[file.parent.name] = verdict
    missing = {'ok': 0, 'failures': 0, 'seconds': 0, 'wrong': ['no verdict: its machine was stopped before the end']}
    one, tries = len(planned) == 1, {}
    for s in planned:
        # A single result is put down without a folder of its own.
        tries.setdefault(s['name'], []).append(found.get(f'{prefix}scene-' + s['id']) or (next(iter(found.values()), missing) if one else missing))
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
        done = play(*rest)
        print(line(done))
        sys.exit(1 if done['wrong'] else 0)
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
