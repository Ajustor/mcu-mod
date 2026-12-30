"""The scenes of the night (.github/workflows/night.yml).
  night.py refs [branch]   which commits to play: master, and the feat/** branch with the latest commit if it is ahead; or that branch only
  night.py tell <folder>   one comment on how it went, in the issue "Essais de la nuit". Whatever is not proven good is told as a failure."""
import json
import os
import pathlib
import subprocess
import sys
import time
from datetime import datetime, timezone

ROOT = pathlib.Path(__file__).resolve().parents[2]
AUTHOR = 'Ajustor'
TITLE = 'Essais de la nuit'
TOLD = 25  # failures in a comment: the others are in the run


def out(*command, text=None):
    return subprocess.run(command, cwd=ROOT, check=True, stdout=subprocess.PIPE, input=text, encoding='utf-8').stdout.strip()


def git(*words):
    return out('git', *words)


def refs(branch):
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
    print(json.dumps(found))


def judged(which, ref, folder, jobs):
    """The lines about one commit, and how many failures there are."""
    who = f'`{ref["branch"]}` (`{ref["commit"][:7]}`)'
    if not ref['can']:
        return [f'- {who} : **pas joué**, cette branche n\'a pas encore les scènes de la nuit (y fusionner master)'], 1
    mine = [(j['name'].split(' / ', 1)[1], j['conclusion']) for j in jobs if j['name'].startswith(which + ' / ')]
    file = folder / which / 'verdicts.json'
    verdicts = json.loads(file.read_text(encoding='utf-8')) if file.exists() else []
    bad = [f'`{v["name"]}` : {v["wrong"][0]}' for v in verdicts if v['wrong']]
    names = {v['name'] for v in verdicts}
    tests = dict(mine).get('unit tests')
    if tests != 'success':
        bad.insert(0, 'les tests unitaires ' + {'failure': 'ou la compilation échouent', None: 'n\'ont pas donné de résultat'}.get(tests, f'n\'ont pas fini ({tests})'))
    if not verdicts:
        bad.append('**aucune scène n\'a donné de résultat** : ' + (', '.join(f'{n} ({c})' for n, c in mine if c != 'success') or 'rien n\'a démarré'))
    # Any other machine that did not end well, and that no verdict speaks of. Those with several scenes have one for each, whatever happened to them.
    bad += [f'{n} : {c}' for n, c in mine if verdicts and c != 'success' and n not in names | {'unit tests', 'table'} and not n.startswith('machine ')]
    good = sum(not v['wrong'] for v in verdicts)
    head = f'- {who} : {good} scène{"s" if good > 1 else ""} sur {len(verdicts)}, {sum(v["ok"] for v in verdicts)} vérifications' + (', tests unitaires bons' if tests == 'success' else '')
    more = [f'  - et {len(bad) - TOLD} autres'] if len(bad) > TOLD else []
    return [head] + ['  - ' + b.replace('\n', ' ') for b in bad[:TOLD]] + more, len(bad)


def comment(refs_, folder, jobs, seconds, link, trial):
    lines, failures = [], 0
    for which, ref in zip(('first', 'second'), refs_):
        said, bad = judged(which, ref, folder, jobs)
        lines += said
        failures += bad
    if not refs_:
        lines, failures = ['- **rien n\'a été joué** : le choix des branches a échoué'], 1
    result = 'tout est bon' if not failures else f'{failures} échec{"s" if failures > 1 else ""}'
    who = '' if trial else f'@{AUTHOR} '
    return f'{who}Nuit du {time.strftime("%d/%m/%Y")} : **{result}**\n\n' + '\n'.join(lines) + f'\n\nDurée : {seconds // 60} min. [Voir le lancement]({link})\n'


def tell(folder):
    repo, run, trial = os.environ['GITHUB_REPOSITORY'], os.environ['GITHUB_RUN_ID'], os.environ.get('TRIAL') == 'true'
    jobs, start = [], None
    try:
        start = out('gh', 'api', f'repos/{repo}/actions/runs/{run}', '-q', '.run_started_at')
        jobs = [json.loads(j) for j in out('gh', 'api', '--paginate', f'repos/{repo}/actions/runs/{run}/jobs?per_page=100', '-q', '.jobs[] | {name, conclusion} | tojson').splitlines()]
    except subprocess.CalledProcessError as e:
        print(f'the jobs are not to be had: {e}', file=sys.stderr)  # then nothing proves that they went well, and the comment says so
    begun = datetime.strptime(start, '%Y-%m-%dT%H:%M:%SZ').replace(tzinfo=timezone.utc).timestamp() if start else time.time()
    text = comment(json.loads(os.environ.get('REFS') or '[]'), pathlib.Path(folder), jobs, int(time.time() - begun), f'https://github.com/{repo}/actions/runs/{run}', trial)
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
        refs((sys.argv + [''])[2])
    elif sys.argv[1:2] == ['tell'] and len(sys.argv) == 3:
        tell(sys.argv[2])
    else:
        sys.exit(__doc__)
