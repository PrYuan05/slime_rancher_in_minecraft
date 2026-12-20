package com.pryuan.mcslime.datagen;

/**
 * SR2's way from the Flutter Gordo down to the Grey Labyrinth's gate, as blocks: zoneStrand_Area4's cellUnderBreach
 * and zoneStrandLabyrinthGate's cellEntryDoor (SR2 scene files) joined, turned (SR2 -z is template +x) and scaled
 * (0.35 across, 0.5 up), the open cave found by casting rays down each column (a surface facing up opens the cell
 * above it, one facing down closes it), then the way made walkable: a ramp out of the pit, a short corridor on into
 * the beam hall (sunk, with daises for the puzzle), one wall of rock across the hall at the beam door, the fallen wall
 * slabs over the deep pit straight into the gate; de-noised, then dressed after SR2 (lamps, pillars, fallen blocks,
 * vines, mushrooms, floating stones). Generated
 * by the strand-route voxelizer (shared notes: strand_route_voxel_2026-12-20.md); do not edit by hand.
 */
final class SsRiftRouteData {
    private SsRiftRouteData() {}

    static final int SX = 124, SY = 36, SZ = 50;
    /** Palette: index 0 leaves the cell unset (the terrain stays). */
    static final String[] PALETTE = {"", "minecraft:cave_air", "mcslime:ss_cave_rock", "mcslime:ss_ruin_stone", "mcslime:ss_ruin_stone_pale", "mcslime:labyrinth_dusk_brick", "mcslime:ss_pink_sand", "minecraft:water", "mcslime:ss_blue_sand", "mcslime:starlight_blue_leaves", "mcslime:starlight_pink_leaves", "mcslime:labyrinth_stone_brick", "mcslime:labyrinth_lilac_brick", "mcslime:labyrinth_indigo_brick", "mcslime:ss_ruin_seam", "mcslime:ss_ruin_carving", "mcslime:ss_star_glow", "mcslime:labyrinth_lamp_bloom", "minecraft:amethyst_cluster[facing=up,waterlogged=false]", "minecraft:mushroom_stem", "mcslime:starlight_violet_leaves", "mcslime:rf_glow_vine[top=true]", "mcslime:rf_glow_vine[top=false]", "mcslime:ss_ruin_stone_rose", "mcslime:labyrinth_capsule_lamp[facing=north]", "mcslime:labyrinth_capsule_lamp[facing=south]", "mcslime:labyrinth_capsule_lamp[facing=east]", "mcslime:labyrinth_capsule_lamp[facing=west]"};
    /** (palette, run) byte pairs, x then z then y, deflated, base64. */
    static final String DATA = String.join("",
            "eNq9fVuLLbt2XpdUqpuqal66Z3evXmvnHMfgtxiHvAbit4AfD5hgCCGG/IaAc4EQyK8wxrEhJPkXxgTjn+GXEOOcJPYvWJHGXaqa",
            "s2evtc9ms3bPUt2kMT4NjZtGPXx9+NX89/N5enir/n2ex4cv8/Cwpr+h+Dulv+HhOMf0t0nXuYdfT3/zvy79+5L+hbl/eHn3r3vw",
            "s39o5pZ+D+nvYn7jddjDP0lv/TQ33r01vlmb2ad/7uE1tfi5PHazW5vY5P/blvqK9LdNb8jPhGt9HsuSxpha/ZB+z/BcF5sxPy3f",
            "1aR+6bkwu7ptdPlKeXY+k49Cem4zYj8dn8k9SjQc4BlIx9yT8nc74/3P6VoPfcBRXGboE7T16W86Hj96nN/bIP2gT9jmgcKBjvPb",
            "vO/07KiUM33AcecnpZ5arv0eco2oj31PfB2aZloavPrG7+G5uTSbc3PikYPjEY4jUjxiLxzQDc8PcH6C3708q8nH59Rizo56Ru8K",
            "/EZsD0vufczt5/JMem7M3DRcTq0OrnfKabxSuB8yBaUNenzKvxG3T+YcvgX7+/jx9nBX+6lpOnMm9x7plMfSlmdWpRO2LeX5EWlk",
            "egYj84HbnhDPmVo7qDm9gxqk20xPev93nCf5nfg64szN44rQNkK/MwacvGOA+yNS4d22ebHYGZUmJW7yvR7fkunRImIiIeZMVFdU",
            "ERaWuU/HHvsnfDrDVV74hO8+2VbC9fttA82N61e2MmI8Pujv9O51/0x+0si05R7fj4RfIg5iuIaB2bXtoWnbtVGe77UVOBiePY02",
            "Y6FFeSbXCBakZWDOlVzPI8AneaXVyAjZtC008xxJlpVmlSdkrHQP4mKGtuHZ4fPhCU7wMAtq8B5foG8WtNyDgJqv7bK5YtNyuA8X",
            "FfdNH3YQAaj/ECpIOsA69h4yYqJav9s+Diy9CA0+VFh4MRx/Nb+fBp6veN3FcPdpgTlNR4+Gz+cFZ3T+faAntIwBpI9HLhuJIbyN",
            "gtgtP+NVvtc8Crscbp9YzutdoWrjp7fb9nUXbd/IfaNZJFl9BQG8NsRmg4E5ra6tmfkTai/5iQW/mxm1u1ZaM4VpFfNZTq/cmtqe",
            "DbfPS1Pxn3ke+Ujuu1z5/WRWhvS8NE5GzExv740uEgvOAlrj9yJhn/N8Z+a+/xHarz1/LNYQV2MjlNjwfGfGB2uzI+rUipBsT3iL",
            "kqy9EkKWhIpgUAK8jqihZQ3MVTMfeoQo87LyEzcsRuYF+6OcTHeNiMPccjJYkWs2WEnX9mltt5jrRZvKlLAYNWeOplcWXTNJjoAr",
            "iLYaLXDa0V6mQssZrdZUIAhRdtiRAh/E0+OPjqdA2lLgMQGaTqJpB9ahGEmtsdqewY7tBENrQk2HdhOgCO3C5o0svYRC1Ron0fgy",
            "ap3VIQZ8p1sbizLsPaIDqR6xR/ikR7M6OOT1arHmEF2CnqdLUyEEUb1y73rSI6Ku1drayNOkzbYgegQ7scBORyjbQ8/IV260ohd+",
            "9krSLF+HWo8gbLqy1vxKpFPYR1O71JLJEb5kxQJsgGfBo7b6nP61tGL9VeJin/wlWd9vAW8u+wzgnsiSWGRQNBTqyCpZaxyJNBAU",
            "eUHiajHE42kYYSu+dyzOHhZcc6e6VbAF8ibaNyvKfIUmv7CuA+8RLJ13EHc0aKoQZ1DTlZizGhGPyralWRQi6FiMpFDKqkKHDbua",
            "zk1Zdg9qriBpaNpCLgklBpVJkdY9WOEDoSl7xRhNIUmmI6EpedESmjytNq2xIacFeT0JbhrB0qjWae6jtYoIT+D1QuqKnqaoccCX",
            "WVblQXGMq2J1D79pZq2nJ0lZ4SksyjdEyovBka9Q5AUvtUSM3FOcpYIip5iZC8xkr+HoeRRrrU/toidc+V1d4wvZt4cO1XfcsJU0",
            "FjOPgApXeHMugA7n0f+KMud/J3mzAlKcH1dEFFmOsmpZjQasUdDEll1+rhX/AUlWB1bUDMyDYTYaiNBkKNAYAXee+HkxSHg2fLa/",
            "7TUnwS3yf8yrR6XLCAbwvYLLiWkenelPEERPM9sGobDCZpTgOL+EAud3fCHb32da79gzKfaQVx31cVZrzf5+Qt+iIOCt4v4vk9aS",
            "7YlPID+8R6uzBe0YMUZjOjE14sweVE9WxUYXHlALj9LjSS24wcj7Gwi5VFLhsti16mLWG8vl3d9ba8qXcmDgWT/YMfIa1ql+LOdn",
            "oDBLJS8el7PaWTwn0GuXeOIQF1GR8Ghk2qORuGfz+3FujYQpOdsU/u0nmet4/IooFR68kU9fOZ9lQcBoSeJ8C/339Eyno8bxktYg",
            "dnJEHYQl1qwaGqMGMSejnYwWu1arwSW8z+34kd+Gw0/VPH608xbfO5IUR41SzhPSV8ZGS+svjmeZxcYJqjGi59UpViK9g1GQPcr8",
            "VrY/0rN8tknTugI6BtE8t7VR/AyyZj8BCkQLIG8FHr+Qj34wGMDfn0ju4NM/k77wg1gwDqJybxTBciAL6Ak09513QsszyAf1DXCf",
            "QdokrHjWjYzWGoFinqzhoHOEcJPvWWSU1upZLkrjQRDiLF7QJzKQlVyixxwV64DcGQUZhafGYle0+zmYXo/scYiGP8mLODr2xEjr",
            "At5snldMSSfjmmHu9UmzIHxE8uFCXMjB7B5Gz55d3wA+urxOCyZn9B+KtH8lX6ZLvkxHvsyrbRYnpEfvoaSnaKgjP8rLrHMcediY",
            "6IvqBTjK48zrpje4CF5WUxhNEFS0FOGDmRnMzCUfw6J+D9UgA0lPw/caFY/EG3vf07LTYvRi64crvXhnc2dk+zgYOcI6n8EIx35c",
            "gRuPo18lQmYkjkQwE73c3GabHT2Toqt64gKu6U0+H+uz0+ythFtRp0J/Q6BWjyO+GzmsWzDHXY7uw4ry95IukZHzfzfIQW5Y9Ihk",
            "ZPScFCneRGlUe+T+gh2T7u/Efi3Ojsx7iuGcASMnksLCDeEhnIuL3jcVcYpDIVEIbeI3Ghlfwn9sOQ+lZDsPJZrPC1gVBp9gqeXV",
            "EtEPNlwkuhz38BXMmLFXYyGV5CpXR8TxzlFR5ypUtYQ4Pwrud/DWbJAVWRsgXEWSBq2RNRV6YN35gqsVxkETivDvr6UzGU1/m/7+",
            "fcp96AWFSP8WZwXlAnj25Rkp8SxXt6uVnUB7DxbrSqhk7yxQw4PsAnydeASz6hCIr5H8feKrC6WVSTO6pTWgL/2BI/GwPkPSb2Bv",
            "gzl3JE+BxdYp5BaLrstSyEIeF9nfaO8Wx8bntPWjnC3VUNqNFK/KtrHaAT73IyyU9aAegYSlvmjLMZdhdfCMQD3xvG5m5IDP9TOh",
            "x1mUnK6h5GtuybhKmg1i4pV8sW2NB4gMOKOrPGtmjYyVdK10XaA4gctybGXJAhGACjcONSJ+lxe/QTQ2CFKPYxey+qqXmM+hbLNn",
            "O9Uj8/vNfJ8KjxfJNcGJ5CNgj9MZVyAoLjt+2VXeuPGodYtB1FK3dIvgutXR07mAMjSQxrOo3518Xe7hoJ6HIDbNqlejFu1nmT/p",
            "aDUYSjpMdJBLc4BYYB5/tyKHD4DDNuk4PaxWip7fTmd+nnU5lFQUKfSkZxv7GNcxOi85MEkyqd4zY9ZbJGmE+T6wEnm7ShHeMreC",
            "0dbVfm6J1460+a7UlUfHlFpRSvWlj3jcxjw0MwW11s7msFyawn8tmBrVDynoGDUyG9myrTyypYQLBiH9Il5P0iAW0+5N+8r4QE/7",
            "qm3ibxeP1WJsM8314uu9ZlkJao5kyYe8NiS8nBKfh/T31wu58q8AGewh/2I0lDfUpF5U/r7lsyc++jzbPCmSH2aVcKgZcVzbUn6V",
            "aCaN01c8wEyypog72PM479wVBHSqP4QSN8vSVAgAfaeQQ+tS39UH5l63s8Z1hqNR9KhG5QRZj45WGIsPX8z9jiWeYG1RPZushKFC",
            "gyLEIoHy24BbjAbUYiR3NObsgDNYXvn6jvDw30F+4KrwmTzeVsMRy8pbbr8Vmm1+izOr+0xYSKtNiQKUdIHoEEopzXYYcTmU+Wee",
            "JaiJUw1zlRtU8dHyOpqWUK5CFbfHTfv2maHwDq42Yhg0E4r0r0BrUqsrC8ortxgvuZwVvoI9OYkXbC0wMJFN6lkur+r9z1xusxSg",
            "zN5s0zC//2NaK77Aau4oDvtWedteN5440XIxL5nue557RNbYkEbRobZZxqkog9iF0r8ueYCxjj4aicDryBWO90VUyTxXs18r/jeY",
            "7xAYLdX8zu0Vvw9b/pM2YlG0lFFj5rh600fCs+HzkjU79dpLO2oMg9x9YL5zbkOe25Hj3pP4tAAD3lGUB9eCTymGhnz/D8p3mOtv",
            "ta/lCsdbkd6vgLMh9yfrB/n5qwfJQhKKc7tZPw2l5t0YS3m9Mu+v4qDQqliaZI2iuzS13A+qb9j5O6i8XG1eyWgsnri3WrSlJSTZ",
            "lRW2YpF3MhcZTSLdY2N5TteunC0qLUcTNz7NaJfMxOngrc8UfJ0r5cwlCT4Qv/+58JtzgzYcr3ytezzPz/uULOjAukqa4+1aIJtt",
            "DZBocy3rh5KnfEb0z9GiBDSAtTHak107wH8YZHXWuA1ja9T45GjyAVw1ryeKdCxbna/k6En9oCy3/Sr9NVxtVXeX1tOsukK/iZ+e",
            "C3qlSMkeT2UWK1dpFk/pCuVqMLyb2pnza3K05A1m1kC5hEk6TC3trgCbLBj9AvW5aHOJwf5DreyM2shoOeUbM8YgOS0LXr9BOXpx",
            "HPN1KLgbIM6NEWBrJ3rVoYdSJ6/XWV0rrQWXM033OBZtfLazmaOkX9o2Rdw2ttnarAbenQH5rQ3tlMmZDS1wAXn4l8TDdmYdvH/4",
            "ffSR510wOTqV+ATRlqxnE0+cWQ88UEXjaVn2OqHqYClSccDKpH6pcuYM+h3FF8fFol+jOQOtZIHfPznOKTetbbG6hXJelJQPGpNU",
            "TaSaMUEji4QXGusF9ynRrOFMem9o/stE4/9KXHieKQsC+UO5TCerexa7RdJ6NzX5X01zstu6KjcdZ0tT2CSWJ2KTCqqAfoT1ruAE",
            "nnH6FqHjSijobtF322os762EOptY0VBR2uZrePQZyzUQe9e1OPGjjyhnvsiOl68Pfyj0Z80Td6W1e9SnHh2Qqx7f11rqI11anIFj",
            "Tce2HMcq1mVQ/U30antuR4JvkHpvW29k0Xmu/aOyl8jX9G6KPOGyjREPOwOIyi/zvEPlPBfAdwgZVi3vuQrWrjxK7vGhpEXLc822",
            "tKHM7wmGwqd5a4PfpIyJglxvG5adqyqatsvurq+pymc80cyTdepRJR/RM+/DaW5Q1H8mCZ/X3116njf5UtXeEvIY2uOuomG/WEv7",
            "Jm2M106vc1Ub51KGik+6ysms9i5c0VaM7JX4cJa7q4tZN2zII/maMrJ26PaJdvJMrdJNspYGu5qC3B1v02+DujSK1YUdiu20ufsp",
            "dipbN5oBYa+mmdV3t1RcSFfI1nkref2LoZoHK+t57qbwDrUON/cwVXTiWbMWVFEr2vj9DGWC+nmL1g0Na1qX69jHqfV9lGs9615X",
            "kbalV3XcDSX1+qWiHT+xogbrL3tU0rZzIS+7m/j+OI187PI+54pCf5q8QC+YkTGBnpp3hqRZ3KkmQdlcXmLJRu9t7QrMLTYXcKhG",
            "MtDa1l6l2Fnn203KkKQPxT7OUPHsDrq4OJCX3NLlj8BD1cPOefJKIX1WppAzK7CsMytn0JgetIysoaBSEHqamXfSWfIepsblTjqu",
            "23sPd/+WdSCjX7TwbNdkb2ErlMN5ptRD2wXrDmQpD7HM6IVyzuo3XvlxKjSNk/WrhR19Aa3QD1PqPdptqHEqemStPcmPGwxlWtnB",
            "XVPmzwvrG2LzSMusb+T3WLpM6g/Y8sf6p42WsEVOLYWztlO13ZGxe2IOnU2eJ4y22LFu59BfwzgDyuY8vuiGu0e36yO5H7HbPNRH",
            "Wr8na5mvDfm965Xj68M/xHUj+tHDjH+aEcWNGYVom5pLTW2TZOadP9jnJ0EPV72w2hW0ZT/ATo//QZJX/yRpWBlvF8wegNyXQTRb",
            "iDmPnT1O9kALz0K9dQqaG/1YzAxXtnmNND1Kj1FbZItvzejnsQANrS6I/f2S99hF9HkMyTfVPvwMJa7YgwNr1OQr7szxlH9jLZQ0",
            "Dh9VPj/N5Pee0eJxVW9hzgWNV0Xp98/TjN3tZ0w1Qhgzhec0/R77iDEx3qPbfILMtnwkff9ifv9AUjHlSEJ2+gXre7CPKB0PmGlx",
            "Ymrm/Xg5PxH25W1651fcx2d9f1sfPvt2naAac0h8xB3lr9LD1vQcs6px/evSG0aoYJPmBmRMXmAdwCo4L8i37K9K2QcBaPlV/C2Z",
            "t1kDaU1uHcaCbE9fyl6HKg4VTG4wUxPw+2qOHY8mW2VvDXt30jhoDad73gAL7UMrGZ5hMflayjfAFuTkYNWXnZGxby/o6CADqKS8",
            "ju3Z1Fp5Nrb9i2l/IR/TYEbf6+8TZVca731nss8k63XQPGnN4dgfy3/DUQKHv2C9gQcnT8E8Fcw5+TTX+wheJAPG3xzVs/oc36GC",
            "yQLH1Y3fezKZ32KpfS6yD94f67/ELIjsH8rz8UE1Fch8oP1GHua35r0HRqXsk3hR3cQc95jDRPl5I2a5EMoiZXw9yb5sqG5Eo/f0",
            "e1jofrYU6M3dwlLiE/rnJWeoykA053I8Jj/XEx3y0SdDi3+MtIA+/my2O2Q+S7YJc7UdKTMDfdrZfoCnBt4BKjY6UqzNWnagvScr",
            "jo9sPu915IPJTKuq68zGzzCa7ORHyfvgdwyUd3WRuBBnxfnV7G2I1O+Ceh6yITqhEMqIU1oLnETMzvNJaHYEmsHcl/Xxs3jPOPOu",
            "l99ZA7L73Tx7TKLJ31s1k+RRY4NZAkoevcaKItOoiBy5inqstzmrZY/lEdKB44nwlsDIfITIkOhNWKPB1Cnw+QkT6LKoDfI+TqoB",
            "xefyiu6jZvV48aXzeQ95bbouy726rphsA8uLiLmyCdNzmiXtpBUUHMuWyW92KTyxnDRUP2u2sWhpRxOBXbaxiChURJqutYeMz63m",
            "OQd6ynGjE64bnVA18onojvtZjjLfM111t8KBxxVZg1BbejUZkcG0nLg36MtE2ZajvLGk9Z+DhMgUhnV86lDOgNaUWzuaf9mzRxqN",
            "ZoXqbrAr1D2Z/IZt+3HTvtWlt9dwzNwPBuHeDYpvPBpBjpwxp2jgeE2zYD7tsahM400/V/GSrdtjS9mpI2s4eKQF0/TfVDT1vCOS",
            "qK96QwuU9Zq3QnlcbOv0tQ+g2pN7jdb299mMxf6+dv0q/vNDmaPgdY/d41z8Jgon/MHqewKat4U35cBrXVStYNunmtbnXbr3mAc/",
            "hYLqv0ia7Bv7oGnt3mqiE9kdnmYgcoHig5yDuaLOS36qbPvxfuofhfLb3zjDJ5shhHutTXwP7NSoPtxt1brRWKme15fVRrxyXhGf",
            "8UV+yl39reQKea/TPChlyi+oak2WPFw7cJ/6ecVLiH9T6cc1CVEXOwqPevX1iCbU3DETDiLfD3eP0fLkqHd7O/vcrmSvVuWI1rAz",
            "u1V1HjjDl/VuvDD9W4prZyrv0z/FZDxZ66ALncpqkKUUnGspGCU2YKk34b4U5AxfFXmF9KLPOaGAs+vkuD06mLEtx3JVO9+UBIcC",
            "j77iQSGbpPZQW+hLYBlLK437Tp6cipxNw5WZudJXPIlglz6Kp8qDLu0w94C4ExetrPgOd+x6z1eZHUMH1rQlR+UkemAkHcfqluf5",
            "Nm9uz5X7+TIMKr+ciXv6gjNBanO03yRPS65kj2X2qLgNT0BOJQvB0TzJ3gydJy5n8CgXqt5MJk59ENo2Jhcc54/bvYIjIo2RJ3HB",
            "tR8pFU1NhXt4c5idyEG7Fl2bSwfgzWrePwyqadzgzYV0lY3mNLCGenUGFTO8PHcyMpz41UxDxa8hW2TgvUFvaqvaNPsxcfXwlL1G",
            "3AOpN/HeSyvRRhqjWnCrxOxxb0R9ZlkKa4dsLaqjGczcHbcW2vs8xKd9lIuHDUePJHsHlsdTaRv2MsNctS75udwZv+qKtd7mro6B",
            "Vv2gWeyD3WkAfNWcx99EzY1sQqlxzfVsOUdRZ+aEHPbEXbhq4n23TYlIT3wv9lQfZ6NBCJWaK9bKInrVt8mhg2jUhKD26iy4qqGv",
            "5HGSEXPtVN6LKlf2IN3DUGIUsnqJFk5QSFQQX4RfC02F/eO0hnijxyBHxa/r0YrhXUXBoyWg/rnfJF96ntke/ErEy5V2VAeuqlRw",
            "Oo050JiHRWtSM+dxrLob2+1ogB/l1rXfNdducVERc2RtxDvWCVnq7OC1hxWgtbyLTrGaxtopmsnOyr97jlxC6yxcol2hOdvUcmfy",
            "BW9+kbwsL/mqT7Ze9V6NahuHm8FyOrHWLndJLsXIK15r5pJtD+VMHcvowPqjcu9dHQFltSdNCVfjacshGCnNI7sqkN2YcW/0NxeM",
            "3wFnUJJUHla1gepXiTX3gPtoUv2EqfRt/2vkD2QM38udZVH/zLxwnEt5A1q79cwxz2ZXcWY0efo3ZP4NO/j0TTw5iLeD7cCV+HPc",
            "aJtHM4pBawVOGPcRme8lfuntCncEXnC9OZxFPyPv+a+l9/EsWdDv6G0M9OlmnaRlacTWtfMlU1pro7jr9B/upb/b9ZIdAGHHD+ru",
            "lpqW/vYae2/hMbL2s9Bb6oIbnTF9e8NbL+cX/toE1k8gqv9uWjdwv4TSPPvM3MaH3R3V5+u8VCKF+Sweb7KEvGo0s/UkeK01cUZd",
            "xxs7Zk/LqnXoddl6i92g97LsWNUjvjkSnfHdo/K+g2azG19FfXw0tTgfUdfDXV6UcZcj/Ux70MsmqD+8biOezANP/sCJYjHAAdpr",
            "5Ur7prJ4lCdnif3YOk6Otbt37otSw0rjcbeO2MdPe21XsroGsZjpSCzXoeTm2Kov4ep1GQGFFqA0TxH71Zl6vUrzP7hJc1dEGVsa",
            "01Totoi9GMqsTuXFWS0iphl7ZmVtedJ4raf30A4rlFe3v1gRzTWDfA9APNpD+RTabRf3JajNX7Le0OI6Ey1wJorgqHoMy4lWKmUj",
            "0nXv5B/AfloPtkmW+5zF7Gxdn7UxVb5bxZNkdWCPa8pPS1O18M7fVtrPNuZc6IXCHaxpZriDtS6g0gO19NCvZ7O7zplqV4OJ7V/4",
            "GtLTn9UXPJnYv66k6T1Ih97scd9yy8ve9Ws1Ro8498ALHY2OkKvUaBvYJnnPerQxVHhL/n4TxbVbyU8U7mV7wfDuQnuGAsg4x9TL",
            "bZ8hZ4j1AZKE7FmwbelKjIVTtPvMdyGWMBaBuhbbSZF2SeNu2BzLlhr/HiP5cJQyCykjFY+C1gUaW/oK0LOiL3rxo3vKXfgEdRMd",
            "V8PLNRRzfTsYN/hpkxRxNGIaF3uNUV5BT9zo1Jpc1VIJuf4wfe0JdyRPqzkeJ7orkGchc8ZjJci0f5i58z+JOw6svnnljKhoatfM",
            "IpvCA3iYfRE1znaPZEmz9epwHiKiqQagrghhkWpHxINGWykK5zDWarJTXPXbbXJ1nOaLePrqF8yTnrgsFU6AKmew3yATlCQ49TvR",
            "KvV5LjXtHr3poFNY2yK3h6DeR0d3pXwtjYGALuOB7pn+k2hQfwf7S/uIlWL8W2O+RyR5HIBriPDCMa6HuhfWs4QJmh2E42bpcNGc",
            "VclyGehJz0hH+q2eOmeyYVq4qlvwS2HcinHxC0bkAlXgMvki4OkQv99JVkGOP6KcP0nMOkezW+MFQkpmL/weJXFeldT8mujfpfyi",
            "dtV8wI5w4Qg3ebei4uWJjgbWmooMoYno8iRHNGLJEW1Mvmh9zUDRbKE+f9WMV5MigzPLEJBkpg4Q0mOwmSL0NTSbY5lRHL3KDZF0",
            "uRbNLpX+kVAJn5nqiZDf8HVuCnrYnYZMHTNuv80hcqpthGb39z1X9LPxklAOoV9tjkmIHAPTGlvp+y1M/bQHHdbkXPO0GPu/TWP/",
            "AmuGx4i0ZHa/ikSxGXSXsmdQlyxu8qXq/u/iwxdPzT2lc0+ym5vPtqvNI4HMbsh+amUc/wksMfwy4mvSSz/zyuep6hTNSC9yc1Rs",
            "ns2bQ3N1TCWnRHOU3xdBxHMxUmezKnEdklzK1uToYt5LU+gLfwy5zPjvn8IYqWKSx+dhvXF6Z8RvHaAH+oV3uEtGreyrg1wOBxTw",
            "e1lvQAHOV3E7GV2P5T6WDV1KnChdXmb16ENObNC8V9Rjcu4ujvzfpRFnXIzqvch2BtaDQMqrB5CzhsA6eU3ejx8k14uz8NqiBt1F",
            "avkjPxozAoi1igS56F6PlTRbWFH6Yl2Yrsz+rY1d/nbFLvJlZy+oO5mskPEa9VTKbSk4rJqH/H6fHiFq5c03PFMfUqa+E0rnnnTR",
            "VdT0c2e/W3jWaqQ2X199qcIdzyjqaBVlmnZc6a+SQO5Uzs99ui4bSWTlj0olm/vLuc2SyzxKBNzsHme69pDv3RJVdd/F6UoeWF7D",
            "j5tsu0fiqkgZzI/nLFjzDSYfNavNfiGyLbLsHpmSRU4rxtBUq+lEY3kG+Qe1JXX1NVkJJZ6XzUx/LnmTMnvMV0RLyppdC7QP3NRR",
            "//rwn4muUGUwa5349lOxQ8vQ8rBXncbs4TrLNWfNkNzmprIWWe9e81VF8odm3kbDkxWAtDwX9by5DmPQXFuxg40t4ey6U6B0Es2V",
            "apmsuhIzRQGXsKK94fz/fI2ipNvQfpfHMj8U8uga9f68u+PJ7VfBwG8Pmjycfd1GKdkvhVc/15ACqermxmq4/Fy5siPtnj3i4FdA",
            "vuhsCaVf4Um8Ql76Ns6mcimjc1XaoqXZwr4Tpen/QN86rzmxKzwdNq+tbUOq8NytRiqkqs+btg1dT5vqIqSrgDQe0wd53ay9zS2L",
            "XMNH/E2jEajKXxgZaP/jao75G4HInX4eMTopx2vFKWwZzPGhCXMprXqMUqyMeWf2dg2Jkl691/Ll6GfiXs/UB1v4i0SW/gtoQUR7",
            "qpBAFCCrxOk+wX1Kb9rc7k5LrtDA3+OYybcQsJaTIANy+MFOw282D6qR5Lkm+ww2Z2aqQJzGN8gI+J5IFMTqDnm/ncZCOpSc4AcH",
            "fxNnelJfO/0mNubvn2r+4hPaEe18+RKScDPXVm3h22Cw9nPUmnjXk88IvDBkgRB/aZ718r3vjiKoziAFJRF8M/AN+Q97XejejAwn",
            "GjHv6aA5TNTIXgzc3UQVgbMeRAj5FyTtpMokcOyp+CK5aLxDtavU5tbf/K5MHXHK/Y7BfMWHq/7I7oEu6hfP4auo6asqn5ja9x+F",
            "fBRpVYl1q+FxuNb6wTf39K5D0cqe1hO3kl+tZa/HyNVRLVeD9YnxTrg859fmtYG9eewZbIWzvBt2JftQI3Tt1Qjmni/e/H5R7eD4",
            "znEPXJWx4w6QXB8oqvbQfZimL4Kz/fNcEzjWrfO9rR/kr9Cnl/pTXmpUEDdFZ+/nQc4Fs7/7CPxdzHrcWH4bKyzPw/Yqt/9a5Tt9",
            "hXpvrh7u+OJTOOb95prZUs/cI41nkt/EY9+ZZ/FMKum2Hlk/26fr0JpnfpjHQSJH5gzyIGrdcXnXjNb6+o0Y+GTkOn0JWXz4qM8w",
            "Xgf9yq3wesWYG+h8M0ecyeKLhuNN/vqi2du80JxOWTy4ZxZn1yaudlv6bnlY8zNLln7DzUvin9NZGN6j0Zaf+y3uu+fuRrp/Mzfz",
            "dyN0n94AX/TgqsWzqRfujS0+a/0+1tFFC1qxenPJ1+SbUa7q3HURbVjczXh7/s6tycC/xkfcJy55vEU72kAbHr/dmL/ferTPnW/n",
            "5OvNleDTDj77mXNeZS00mjvnUYKXvPo+k1dfjHg3Z9KGLF9XrMnNO7w97W9P63veXY51m/8PcBq+shUbqbl7jc9Hrl7aqh44Eee9",
            "4STW7nKWk0PByZ2jH42vP/EM3XA1+9fU4xZzNNmRr20EeytueOkN76e6vdV6I5G4HMgrN8rXQEQfpzdpjsEBsvgg0htJK4g7nqHB",
            "6EqD0ZVo/f5peBkpzlZyZLo0u+3M1V7mx69Wx7rG4UF8+ON8gCyDTlpmqn7Q2Qxc/HaaZM4G06ux/EJH0Mq4yPmOOD/J14OG0jNH",
            "dbrR25u9HRkDf4OZnBRxT9HJ1VUIGCB7d62lcbTfwGbuvooewS2HlnskLXOWTePmqvE7sfDB+T3/KPP7HSyIBDc5NvzFkBWzdEzF",
            "s4k90egXsF8jsNa1rVZu2gOvnVhNl35ZDNCXyoLZ9xC0igfJAahV0dG3bud0/ZEqUAb0Y/CYInl+TrWV+na3LLglGZ6fXTVz58XG",
            "Ek3rfG/rPm4+YEkdjT18i/M5ryb2Jg8vzSFTgd4TF8WXwN4eao87XHdaK9TXvE+eCfw6N9nbk9Qm8oIH/o41V6CFyGlE2+sH+VLD",
            "ETlOd7YFxyFbKPKevvlunrctf0/Ltjzdx9uPcHzn2t7T7uSdc7c4/bixzm5drVgFCyt2YOlwDIe5uYBnsk2eybCaTLqqbRC5vVhd",
            "kJFR+hWsTBBNoDdnBs0nE9y4Fb/RGAEVK39ho0LCb8xvGWNkseXIoNVHcQ3pa707fM/qT5XUv5PjlU0HtvThR+Y7c9mzZzq2+rWA",
            "QpN72uHwfVwPxPF5w9Pe7EMbdnmNfvWJvno6pZU+64EH4e3vEG879Grf5ukH5fb8I3Pwe7xsjzuelMITkjTwNvYmBp61NMvL5yKW",
            "bLMh9nMg9vg4SFaGfE8G9LURvtLniVeevss5Eo9+L2npIonpqgF6DJXgSroBx07yLXvmTG5pRQO2reV1L0ejb/7kXLzuqcpV5KZY",
            "UQDn2zhaPTvR8qjHXNEk2h0aL5IpVEdr552sJcyx0nqkF8zoMZpXnlfea8+2HPz3yEFPEnRu7uDh2753491ZtxAPxt3W4T4PxP28",
            "gf0Kfozg/WmJA29ptAeM9KB3SHKwpiKvbjT0brT2o6liVc6XsmqbkznzUtD/taD9n1yjfc55Gbv1HurfWtU21J+31B9b9aNuzxy+",
            "kepTilIORO9XiAMOlZy6XMnQu5TZHL76GhhYiOSjAevws1DzT6mOjStWuaOMqwe6jpQjHUsvrLXAwzXfSHeTrqX9uIht7yrJ9o3+",
            "8ETTLnYs/7PmflP2P27Wgfmd7A7IIaq+jfUXRFOOVm4p6qJTz+eGrp9u0HRDt/A+Nb+rdd22lvRWFPRagxT+9gnPfsQMZ4vqazyY",
            "7LcU4n4G05N888DZ+mw5MisZhK+Q1w9fhSKO/E3iyDSffC9yGvJp/GTn7w1q923htTFnOrBC3G1uYCyXV5yfjHt2JniuZptWKKjY",
            "arjyQlVJeI+K0xqSVe1eG6td9yo6s/+BOew7qnrJ1Rf+X4olx/mcZw3oqciHkb8jIKty/4386O/kxne1fg8nkmbexpTTE0ku5EwO",
            "0mKgviHOGORB1LzjazG1iv5+EtovJjt+Sm86+2BqBPdzZfPRN3emjS/QV9U1Otm7xH31O/c1UCW4vq/HSsvr/rsawOXu2woPyc69",
            "4nvdnIv9bv8b8ND74kzKg6K6Mq7STZ5nu7NPIqvLrahJzZmusD1K7uTawh3k1QywUnB/1geLpvuPR5lF3/oEPj7acePvcX+niJXV",
            "zS5uz0VF9eSDMt8f6nVHWPGFuq8P/4zo4ym/fFsN+Pt/X0r+XsmMvbo7IqD/0Kxe3s0FQnxrjoLJo3UatS++boWjlmruP9GombvP",
            "VyouX9OD6PsDNKpnM8JPsguwHN8fY9W4zxy14Kz07xmN9atfH8/LXNsfV8Z2Nln7Rsvz9PVKO5r/haPhOvKUGVMeXxvbC1JB8yEh",
            "P052gFKtft0n+Fp4+dvSLq4tq0uzq6f+YPr+9eG3UssbjQD3Eb0a5GFd+kjV3mEepvnpqTpIA7bE2+x9Y+01yJWrvxmb//szetfv",
            "pxn+Q/r323C3veKn/s//f4tN6FY=");

    /** Decodes the cells: [x][y][z] palette indices. */
    static byte[][][] cells() {
        byte[] z;
        try {
            java.util.zip.Inflater inf = new java.util.zip.Inflater();
            inf.setInput(java.util.Base64.getDecoder().decode(DATA));
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            while (!inf.finished()) o.write(buf, 0, inf.inflate(buf));
            z = o.toByteArray();
        } catch (java.util.zip.DataFormatException e) {
            throw new IllegalStateException(e);
        }
        byte[][][] c = new byte[SX][SY][SZ];
        int i = 0;
        for (int p = 0; p < z.length; p += 2) for (int r = 0; r < (z[p + 1] & 0xFF); r++, i++) {
            int x = i / (SZ * SY), zz = (i / SY) % SZ, y = i % SY;
            c[x][y][zz] = z[p];
        }
        return c;
    }
}
