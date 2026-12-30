#!/usr/bin/env python3
"""Teaches the mood scan's model (shared/.../MoodModel.kt) from the owner's mood examples, and writes mood-model.bin.

    python3 teach.py rows.json table.csv ../../shared/src/main/resources/mood-model.bin check.csv

rows.json:  the examples, a list of {"id", "truth": [moods]} (never commit it: it is the owner's).
table.csv:  a line a song in the same order: its id, then MoodModel.inputs of it, made by the app's own code.
check.csv:  written: what the model says of each song, to compare with the app's own reading of the file (never commit it).

It says how right the model is on songs it wasn't given (6 parts, 3 times) before it is taught with all of them.
Needs numpy, scikit-learn, lightgbm, joblib. How the table is made: docs/rebuild/MOOD_EXAMPLES.md.
"""
import gzip, json, struct, sys, warnings
import numpy as np, lightgbm as lgb
from joblib import Parallel, delayed
from sklearn.ensemble import ExtraTreesClassifier
from sklearn.model_selection import KFold
warnings.filterwarnings("ignore")
ALL = ["Happy", "Bittersweet", "Energetic", "Calm", "Groovy", "Dreamy", "Focus", "Romantic", "Friendship", "Sad"]
AXIS = ["Calm", "Groovy", "Energetic"]   # taught a second time without the words, for songs whose words weren't read
WORDS = list(range(157, 171)) + list(range(261, 282))   # which inputs are the words'
TREES, LEAVES, MANY, LEAF = 140, 8, 60, 8

def fit(X, y, seed):
    a = lgb.LGBMClassifier(n_estimators=TREES, learning_rate=.04, num_leaves=LEAVES, min_child_samples=15, colsample_bytree=.2,
                           subsample=.8, subsample_freq=1, reg_lambda=5, verbose=-1, n_jobs=1, random_state=seed).fit(X, y)
    b = ExtraTreesClassifier(MANY, min_samples_leaf=LEAF, max_features=.2, n_jobs=1, random_state=seed).fit(X, y)
    return a, b
def prob(m, X): return (m[0].predict_proba(X)[:, 1] + m[1].predict_proba(X)[:, 1]) / 2
def F(a, b): return 2 * (a & b).sum() / max(1, a.sum() + b.sum())
def cut(p, y):
    """The likelihood from which a mood is given: where found and right balance best, smoothed over its neighbours."""
    c = np.quantile(p, np.linspace(.02, .98, 97)); v = np.array([F(p >= t, y) for t in c])
    return c[np.convolve(np.pad(v, 3, mode="edge"), np.ones(7) / 7, "valid").argmax()]

def heads(X, Y):
    """(name, inputs with the words blanked or not, answers)"""
    Z = X.copy(); Z[:, WORDS] = 0
    return [(m, X, Y[:, i]) for i, m in enumerate(ALL)] + [(m + " no words", Z, Y[:, ALL.index(m)]) for m in AXIS]

def tree(o, node):
    """A tree, the 'yes' side straight after its question: which input it asks about, the line, how far to the 'no' side."""
    if node[0] is None: o.append((None, node[1])); return
    f, t, l, r = node; at = len(o); o.append(None); tree(o, l); o[at] = (f, t, len(o) - at); tree(o, r)
def of_lgb(n): return (None, n["leaf_value"]) if "leaf_value" in n else (n["split_feature"], n["threshold"], of_lgb(n["left_child"]), of_lgb(n["right_child"]))
def of_sk(t, i=0):
    if t.children_left[i] < 0: v = t.value[i][0]; return (None, v[1] / v.sum())
    return (int(t.feature[i]), float(t.threshold[i]), of_sk(t, t.children_left[i]), of_sk(t, t.children_right[i]))
def below(t):
    """The nearest 4-byte number not above t, so that 'at most' means the same in the app."""
    f = np.float32(t); return float(f if float(f) <= t else np.nextafter(f, np.float32(-np.inf)))
def write(trees):
    b = struct.pack(">H", len(trees))
    for t in trees:
        o = []; tree(o, t); b += struct.pack(">H", len(o))
        for x in o: b += struct.pack(">Hf", 65535, x[1]) if x[0] is None else struct.pack(">HfH", x[0], below(x[1]), x[2])
    return b

if __name__ == "__main__":
    rows, table, out, check = sys.argv[1:5]
    R = json.load(open(rows)); T = {l.split(",")[0]: l.rstrip("\n").split(",") for l in open(table)}; n = 282
    R = [r for r in R if r["id"] in T and r.get("sound", True)]
    X = np.array([[float(v) for v in T[r["id"]][1:n + 1]] for r in R], np.float32); Y = np.array([[m in r["truth"] for m in ALL] for r in R])
    H = heads(X, Y); P = np.zeros((3, len(R), len(H))); J = []
    for s in range(3):
        for tr, te in KFold(6, shuffle=True, random_state=s + 1).split(X):
            for j, (_, Z, y) in enumerate(H): J.append((s, tr, te, j, Z, y))
    for (s, tr, te, j, Z, y), p in zip(J, Parallel(4)(delayed(lambda tr, te, Z, y, s: prob(fit(Z[tr], y[tr], s), Z[te]))(tr, te, Z, y, s) for s, tr, te, j, Z, y in J)): P[s, te, j] = p
    P = P.mean(0); C = [cut(P[:, j], h[2]) for j, h in enumerate(H)]
    print(len(R), "songs;", " ".join(f"{h[0]} {F(P[:, j] >= C[j], h[2]):.0%} (from {C[j]:.2f})" for j, h in enumerate(H)))
    M = Parallel(4)(delayed(fit)(Z, y, 1) for _, Z, y in H)
    b = b"MOOD" + struct.pack(">HHH", 1, n, len(H))
    for j, (name, _, _) in enumerate(H):
        k = name.encode(); b += struct.pack(">H", len(k)) + k + struct.pack(">f", C[j])
        b += write([of_lgb(t["tree_structure"]) for t in M[j][0].booster_.dump_model()["tree_info"]]) + write([of_sk(e.tree_) for e in M[j][1].estimators_])
    open(out, "wb").write(gzip.compress(b, 9, mtime=0)); print("written:", len(b), "bytes, packed", len(gzip.compress(b, 9)))
    with open(check, "w") as f:
        q = np.stack([prob(M[j], H[j][1]) for j in range(len(H))], 1)
        for r, v in zip(R, q): f.write(r["id"] + "," + ",".join(f"{x:.6f}" for x in v) + "\n")
