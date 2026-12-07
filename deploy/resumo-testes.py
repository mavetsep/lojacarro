"""Resume os relatorios reais do Surefire e do JaCoCo (nada e inventado: tudo vem de target/)."""
import csv
import glob
import os
import xml.etree.ElementTree as ET

for modulo in ('carros-api', 'logs-api'):
    print('==', modulo)
    total = [0, 0, 0, 0]
    for arq in sorted(glob.glob(f'{modulo}/target/surefire-reports/*.xml')):
        t = ET.parse(arq).getroot()
        v = [int(t.get(k)) for k in ('tests', 'failures', 'errors', 'skipped')]
        total = [a + b for a, b in zip(total, v)]
        print('  %-24s testes=%-3d falhas=%d erros=%d ignorados=%d' % (os.path.basename(arq)[5:-4].split('.')[-1], *v))
    print('  TOTAL testes=%d falhas=%d erros=%d ignorados=%d' % tuple(total))
    linhas = list(csv.DictReader(open(f'{modulo}/target/site/jacoco/jacoco.csv', encoding='utf-8')))
    soma = lambda k: sum(int(r[k]) for r in linhas)
    lc, lm, bc, bm, ic, im = (soma(k) for k in ('LINE_COVERED', 'LINE_MISSED', 'BRANCH_COVERED', 'BRANCH_MISSED', 'INSTRUCTION_COVERED', 'INSTRUCTION_MISSED'))
    print('  cobertura: linhas %d/%d = %.1f%% | branches %d/%d = %.1f%% | instrucoes %.1f%%' % (
        lc, lc + lm, 100 * lc / (lc + lm), bc, bc + bm, 100 * bc / max(1, bc + bm), 100 * ic / (ic + im)))
