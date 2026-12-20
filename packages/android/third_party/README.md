# Third-party files

`app/src/main/res/font/stamp_black.ttf` and `stamp_heavy.ttf` are static cuts of
[Roboto Flex](https://github.com/googlefonts/roboto-flex) (SIL Open Font License 1.1, see
`RobotoFlex-OFL.txt`), at width 151 and weight 1000 and 800, standing in for SF Pro Expanded
on iOS. To make them again:

```sh
pip install fonttools
fonttools varLib.instancer --static -o stamp_black.ttf "RobotoFlex[GRAD,opsz,slnt,wdth,wght].ttf" wdth=151 wght=1000 opsz=36 slnt=0 GRAD=0
fonttools varLib.instancer --static -o stamp_heavy.ttf "RobotoFlex[GRAD,opsz,slnt,wdth,wght].ttf" wdth=151 wght=800 opsz=36 slnt=0 GRAD=0
```
