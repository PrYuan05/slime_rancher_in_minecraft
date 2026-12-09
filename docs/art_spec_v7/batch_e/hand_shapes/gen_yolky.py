"""Yolky 32 grid: wide egg white w (cream) as a flat ellipse, yolk dome a on top with its lighter lower lip c."""
import numpy as np
from collections import Counter
N, K = 32, 8
def ell(px, py, cx, cy, rx, ry):
    return ((px - cx) / rx) ** 2 + ((py - cy) / ry) ** 2 <= 1
def paint(px, py):
    c = '.'
    if ell(px, py, 16.0, 19.6, 13.9, 7.4): c = 'w'
    if ell(px, py, 16.0, 13.8, 9.8, 8.0):
        c = 'a' if ell(px, py, 16.0, 12.6, 9.8, 7.6) else 'c'
    return c
g = [''.join(Counter(paint(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K)).most_common(1)[0][0]
             for x in range(N)) for y in range(N)]
print('\n'.join(g))
