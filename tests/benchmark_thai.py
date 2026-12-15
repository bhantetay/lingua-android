#!/usr/bin/env python3
"""Optional comparison of real upstream tokenizers on a user-supplied gold corpus.
Input UTF-8, one line per passage, gold word breaks denoted by |. Retain all spaces.
Install PyThaiNLP and AttaCut in a separate Python venv; not Android dependencies.
Reports micro boundary precision/recall/F1, runtime, and failed passages.
"""
import argparse, time

def boundaries(parts):
    result, pos = set(), 0
    for token in parts[:-1]:
        pos += len(token)
        result.add(pos)
    return result

def evaluate(name, tokenize, gold):
    tp = fp = fn = failed = 0
    start = time.perf_counter()
    for parts in gold:
        source = ''.join(parts)
        want = boundaries(parts)
        try:
            actual = list(tokenize(source))
            if ''.join(actual) != source:
                failed += 1
                fn += len(want)
                continue
        except Exception:
            failed += 1
            fn += len(want)
            continue
        got = boundaries(actual)
        tp += len(want & got); fp += len(got - want); fn += len(want - got)
    p = tp / max(1, tp + fp); r = tp / max(1, tp + fn)
    print(f'{name}: P={p:.4f}, R={r:.4f}, F1={2*p*r/max(1e-12,p+r):.4f}, failures={failed}/{len(gold)}, seconds={time.perf_counter()-start:.3f}')

if __name__ == '__main__':
    parser = argparse.ArgumentParser(__doc__)
    parser.add_argument('corpus')
    args = parser.parse_args()
    with open(args.corpus, encoding='utf-8') as f:
        gold = [line.rstrip('\n\r').split('|') for line in f if line.strip()]
    if not gold or any('' in p for p in gold):
        raise SystemExit('Corpus must contain nonempty gold tokens')
    try:
        from pythainlp.tokenize import word_tokenize
    except ImportError:
        raise SystemExit('Install pythainlp in your benchmark environment first')
    evaluate('PyThaiNLP newmm', lambda s: word_tokenize(s, engine='newmm', keep_whitespace=True), gold)
    try:
        from attacut import tokenize
    except ImportError:
        print('AttaCut unavailable; install it separately to compare')
    else:
        evaluate('AttaCut', tokenize, gold)
