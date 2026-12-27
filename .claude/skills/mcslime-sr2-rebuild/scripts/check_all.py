"""Every offline check for sr2_bld buildings, side by side, one line each.

Run from the root of the repo:
    python -I -X utf8 .claude/skills/mcslime-sr2-rebuild/scripts/check_all.py <building> [<building> ...] [--full]

Without a building only the checks of the whole repo run (metal palette, tree trunks of every building, hand-painted pictures).
--full prints everything the checks say; otherwise only the last lines of those that want a look. No game, no lock, nothing is written.
Exit code 1 when one wants a look. Loose pieces of turned bars, ivy and hidden light only are left out: they hang on what is beside them, and the
plain check, which goes by whole faces, can't tell. The others are listed; one of them can still be right, so look before you mend.
"""
import os
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor

BLD = 'src/main/resources/data/mcslime/structure/sr2_bld'
HANGS = {'labyrinth_copper_trim', 'labyrinth_ivy', 'light', 'labyrinth_round_lining', 'labyrinth_waterworks_lining'}


def building(said):
    """what is left of check_building's report: overlaps, open water, doubles, faulty pools, loose pieces of something that can't hang by itself"""
    left = []
    for line in said[:-1]:
        piece = re.findall(r"\('([^']+)', \d+\)", line)
        if piece:
            keep = set(piece) - HANGS
        elif line.startswith('water: '):
            keep = not re.search(r'bot_air=0 +side_exp=0', line)
        elif line.startswith(('overlap ', 'duplicates: ', 'water outside')):
            keep = not re.search(r': (0$|0 |no origin)', line)
        else:
            keep = not re.match(r'== |6-conn|pool |\s+\d+ [a-z_]+:', line)
        if keep:
            left.append(line)
    return left


def run(job):
    what, args = job
    p = subprocess.run([sys.executable, '-I', '-X', 'utf8', *args], capture_output=True, text=True, encoding='utf-8', errors='replace')
    said = [line for line in (p.stdout + p.stderr).splitlines() if line.strip()]
    return what, p.returncode, said


def main():
    names = [a for a in sys.argv[1:] if not a.startswith('--')]
    full = '--full' in sys.argv
    if not os.path.isdir(BLD):
        sys.exit('run it from the root of the repo')
    missing = [n for n in names if not os.path.exists(f'{BLD}/{n}.nbt')]
    if missing:
        sys.exit('no such building: ' + ', '.join(missing))
    files = [f'{BLD}/{n}.nbt' for n in names]
    jobs = [('metal palette', ['docs/art_spec_v7/labyrinth/materials.py', '--check']),
            ('hand-painted pictures', ['docs/art_spec_v7/hand_painted.py']),
            ('tree trunks', ['scripts/sr2/mod_trees.py', 'check', *files])]
    for n, f in zip(names, files):
        jobs += [(f'{n}: block states', ['scripts/sr2/check_states.py', f]),
                 (f'{n}: overlap, water, loose pieces', ['scripts/sr2/check_building.py', n, '--all-pieces']),
                 (f'{n}: pits', ['scripts/sr2/check_pits.py', n])]
    look = 0
    with ThreadPoolExecutor(max_workers=4) as pool:
        for what, code, said in pool.map(run, jobs):
            left = building(said) if 'loose pieces' in what and code else []
            if 'loose pieces' in what and code and not left:
                code = 0
            look += code != 0
            print(f"{'ok  ' if code == 0 else 'LOOK'} {what} | {said[-1].strip()[:200] if said else ''}")
            if full or code != 0:
                for line in said if full else left[:12] or said[-12:-1]:
                    print('       ' + line[:220])
    print(f'{len(jobs)} checks, {look} to look at')
    sys.exit(1 if look else 0)


if __name__ == '__main__':
    main()
