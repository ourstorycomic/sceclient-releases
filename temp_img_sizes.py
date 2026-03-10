from PIL import Image
import pathlib
names=['singleplayer.png','multiplayer.png','leaderboard.png','option.jpg','language.png','leave.jpg']
for name in names:
    p=pathlib.Path('src/main/resources/assets/minecraft/sceclient')/name
    try:
        with Image.open(p) as img:
            print(name, img.size)
    except Exception as e:
        print(name,'error',e)
