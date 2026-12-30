"""The scenes of the night (.github/workflows/night.yml).
  night.py refs [branch] [scenes]   which commits to play: master, and the feat/** branch with the latest commit if it is ahead; or that branch only;
                           and which of the scenes tonight on a slow machine, on the last of them
  night.py tell <folder>   one comment on how it went, in the issue "Essais de la nuit". Whatever is not proven good is told as a failure."""
import io
import json
import os
import pathlib
import subprocess
import sys
import time
import zipfile
from datetime import datetime, timezone

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import changed  # noqa: E402
import scenes as played  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
AUTHOR = 'Ajustor'
TITLE = 'Essais de la nuit'
TOLD = 25  # failures in a comment: the others are in the run
NIGHTS = 5  # to play all of them on a slow machine
DAYS = 14  # of plays, to say how often a scene is red: as long as their tables are kept
SEARCH = 240  # seconds to read these tables, the latest first: the comment must not wait for more


def out(*command, text=None):
    return subprocess.run(command, cwd=ROOT, check=True, stdout=subprocess.PIPE, input=text, encoding='utf-8').stdout.strip()


def git(*words):
    return out('git', *words)


def tonight(words, day):
    """One in five of the scenes, others each night; the few that are asked for by hand, all of them."""
    names = sorted(s['name'] for s in played.chosen(words)[0])
    return names[day % NIGHTS::NIGHTS] if len(names) > NIGHTS * 4 else names


def refs(branch, words='all'):
    names = [branch] if branch else ['master']
    if not branch:
        latest = git('for-each-ref', '--sort=-committerdate', '--count=1', '--format=%(refname:lstrip=3)', 'refs/remotes/origin/feat')
        if latest and int(git('rev-list', '--count', f'origin/master..origin/{latest}')):
            names.append(latest)
    found = []
    for name in names:
        commit = git('rev-parse', f'origin/{name}^{{commit}}')
        # A branch older than all this cannot be played: it is said, and not passed over.
        can = not subprocess.run(['git', 'cat-file', '-e', f'{commit}:tools/scenes/night.py'], cwd=ROOT, stderr=subprocess.DEVNULL).returncode
        found.append({'branch': name, 'commit': commit, 'can': can})
    plays = [f['commit'] if f['can'] else '' for f in found] + ['']
    with open(os.environ.get('GITHUB_OUTPUT', os.devnull), 'a', encoding='utf-8') as output:
        output.write(f'first={plays[0]}\nsecond={plays[1]}\nrefs={json.dumps(found)}\n')
        output.write(f'slow={plays[1] or plays[0]}\nrough={changed.said(tonight(words.split(), int(time.time() // 86400)))}\n')
    print(json.dumps(found))


def judged(which, ref, folder, jobs, tests=True):
    """The lines about one commit, and how many failures there are."""
    who = f'`{ref["branch"]}` (`{ref["commit"][:7]}`)'
    if not ref['can']:
        return [f'- {who} : **pas joué**, cette branche n\'a pas encore les scènes de la nuit (y fusionner master)'], 1
    mine = [(j['name'].split(' / ', 1)[1], j['conclusion']) for j in jobs if j['name'].startswith(which + ' / ')]
    file = folder / which / 'verdicts.json'
    verdicts = json.loads(file.read_text(encoding='utf-8')) if file.exists() else []
    bad = [f'`{v["name"]}` : {v["wrong"][0]}' for v in verdicts if v['wrong']]
    names = {v['name'] for v in verdicts}
    wanted, tests = tests, dict(mine).get('unit tests')
    if wanted and tests != 'success':
        bad.insert(0, 'les tests unitaires ' + {'failure': 'ou la compilation échouent', None: 'n\'ont pas donné de résultat'}.get(tests, f'n\'ont pas fini ({tests})'))
    if not verdicts:
        bad.append('**aucune scène n\'a donné de résultat** : ' + (', '.join(f'{n} ({c})' for n, c in mine if c != 'success') or 'rien n\'a démarré'))
    # Any other machine that did not end well, and that no verdict speaks of. Those with several scenes have one for each, whatever happened to them.
    bad += [f'{n} : {c}' for n, c in mine if verdicts and c != 'success' and n not in names | {'unit tests', 'table'} and not n.startswith('machine ')]
    good = sum(not v['wrong'] for v in verdicts)
    head = f'- {who} : {good} scène{"s" if good > 1 else ""} sur {len(verdicts)}, {sum(v["ok"] for v in verdicts)} vérifications' + (', tests unitaires bons' if tests == 'success' else '')
    more = [f'  - et {len(bad) - TOLD} autres'] if len(bad) > TOLD else []
    return [head] + ['  - ' + b.replace('\n', ' ') for b in bad[:TOLD]] + more, len(bad)


def tables(repo):
    """What was played in the last days, wherever that was: (branch, when, verdict), the oldest first."""
    found, oldest, until = [], time.time() - DAYS * 86400, time.time() + SEARCH
    for name in ('rough-table', 'first-table', 'second-table', 'table'):
        for page in range(1, 6):
            kept = json.loads(out('gh', 'api', f'repos/{repo}/actions/artifacts?name={name}&per_page=100&page={page}'))['artifacts']
            for one in kept:
                when = datetime.strptime(one['created_at'], '%Y-%m-%dT%H:%M:%SZ').replace(tzinfo=timezone.utc).timestamp()
                if one['expired'] or when < oldest or time.time() > until:
                    continue
                got = subprocess.run(['gh', 'api', f'repos/{repo}/actions/artifacts/{one["id"]}/zip'], cwd=ROOT, stdout=subprocess.PIPE)
                if got.returncode:
                    continue
                with zipfile.ZipFile(io.BytesIO(got.stdout)) as pack:
                    for v in json.loads(pack.read('verdicts.json')) if 'verdicts.json' in pack.namelist() else []:
                        # A run that was stopped says nothing of its scenes; and the first tables had one play of each.
                        if not any('its machine was stopped' in w for w in v['wrong']):
                            found.append((one['workflow_run']['head_branch'], when, {'runs': 1, 'passes': int(not v['wrong']), **v}))
            if len(kept) < 100:
                break
    return sorted(found, key=lambda f: f[1])


def wavering(found):
    """Those that were red, then green, on one branch: how often they were red, everywhere. Cured since, or not to be trusted."""
    lines = []
    for slow in (False, True):
        mine = [(b, v) for b, _, v in found if bool(v.get('rough')) == slow]
        for name in sorted({v['name'] for _, v in mine}):
            of_it = [(b, v) for b, v in mine if v['name'] == name]
            red, back = set(), False
            for branch, v in of_it:
                back |= v['passes'] > 0 and (branch in red or v['passes'] < v['runs'])
                if v['passes'] < v['runs']:
                    red.add(branch)
            if back:
                plays, bad = sum(v['runs'] for _, v in of_it), sum(v['runs'] - v['passes'] for _, v in of_it)
                lines.append((bad / plays, f'`{name}`{" sur machine lente" if slow else ""} : {bad} sur {plays}'))
    return [text for _, text in sorted(lines, reverse=True)]


def slow(folder, jobs, commit):
    """The lines about the slow machine, and how many failures there are."""
    ref = next((r for r in json.loads(os.environ.get('REFS') or '[]') if r['commit'] == commit), None)
    if not ref:
        return [], 0
    lines, bad = judged('rough', ref, folder, jobs, tests=False)
    file = folder / 'rough' / 'verdicts.json'
    numbers = {v['name']: v['hard'] for v in (json.loads(file.read_text(encoding='utf-8')) if file.exists() else []) if v.get('hard')}
    lines[0] = lines[0].replace(' : ', ', sur une machine lente : ', 1)
    if numbers:
        lines.append('  - pour les revoir : ' + ', '.join(f'`ROUGH={n[0]} tools/work/remote.sh {name}`' for name, n in list(numbers.items())[:TOLD]))
    return lines, bad


def comment(refs_, folder, jobs, seconds, link, trial, found=()):
    lines, failures = [], 0
    for which, ref in zip(('first', 'second'), refs_):
        said, bad = judged(which, ref, folder, jobs)
        lines += said
        failures += bad
    said, bad = slow(folder, jobs, os.environ.get('SLOW'))
    lines += said
    failures += bad
    if not refs_:
        lines, failures = ['- **rien n\'a été joué** : le choix des branches a échoué'], 1
    result = 'tout est bon' if not failures else f'{failures} échec{"s" if failures > 1 else ""}'
    try:
        shaky = wavering(found)
    except (KeyError, TypeError) as e:  # how the night went is told whatever the older tables look like
        shaky = []
        print(f'the tables of the last days are not understood: {e!r}', file=sys.stderr)
    unsure = f'\n\nRouges puis vertes, sur {DAYS} jours :\n' + '\n'.join('- ' + s for s in shaky[:TOLD]) + (f'\n- et {len(shaky) - TOLD} autres' if len(shaky) > TOLD else '') if shaky else ''
    who = '' if trial else f'@{AUTHOR} '
    return f'{who}Nuit du {time.strftime("%d/%m/%Y")} : **{result}**\n\n' + '\n'.join(lines) + unsure + f'\n\nDurée : {seconds // 60} min. [Voir le lancement]({link})\n'


def tell(folder):
    repo, run, trial = os.environ['GITHUB_REPOSITORY'], os.environ['GITHUB_RUN_ID'], os.environ.get('TRIAL') == 'true'
    jobs, start = [], None
    try:
        start = out('gh', 'api', f'repos/{repo}/actions/runs/{run}', '-q', '.run_started_at')
        jobs = [json.loads(j) for j in out('gh', 'api', '--paginate', f'repos/{repo}/actions/runs/{run}/jobs?per_page=100', '-q', '.jobs[] | {name, conclusion} | tojson').splitlines()]
    except subprocess.CalledProcessError as e:
        print(f'the jobs are not to be had: {e}', file=sys.stderr)  # then nothing proves that they went well, and the comment says so
    begun = datetime.strptime(start, '%Y-%m-%dT%H:%M:%SZ').replace(tzinfo=timezone.utc).timestamp() if start else time.time()
    try:
        found = tables(repo)
    except (subprocess.CalledProcessError, KeyError, ValueError, zipfile.BadZipFile) as e:
        found = []
        print(f'the tables of the last days are not to be had: {e}', file=sys.stderr)
    text = comment(json.loads(os.environ.get('REFS') or '[]'), pathlib.Path(folder), jobs, int(time.time() - begun), f'https://github.com/{repo}/actions/runs/{run}', trial, found)
    print(text)
    title = f'{TITLE} (essai, à ignorer)' if trial else TITLE
    # Only an issue this workflow opened: anybody may give theirs the same title.
    known = [json.loads(i) for i in out('gh', 'api', '--paginate', f'repos/{repo}/issues?state=all&creator=github-actions%5Bbot%5D&per_page=100', '-q', '.[] | {number, title} | tojson').splitlines()]
    number = next((i['number'] for i in known if i['title'] == title), None)
    if number is None:
        body = 'Un commentaire par nuit. Un matin sans commentaire : les essais n\'ont pas eu lieu, ce n\'est pas bon signe.'
        number = json.loads(out('gh', 'api', f'repos/{repo}/issues', '--input', '-', text=json.dumps({'title': title, 'body': body})))['number']
    out('gh', 'api', f'repos/{repo}/issues/{number}/comments', '--input', '-', text=json.dumps({'body': text}))
    if trial:
        out('gh', 'api', '-X', 'PATCH', f'repos/{repo}/issues/{number}', '-f', 'state=closed')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    if sys.argv[1:2] == ['refs']:
        refs(*(sys.argv + ['', 'all'][len(sys.argv) - 2:])[2:4])
    elif sys.argv[1:2] == ['tell'] and len(sys.argv) == 3:
        tell(sys.argv[2])
    else:
        sys.exit(__doc__)
