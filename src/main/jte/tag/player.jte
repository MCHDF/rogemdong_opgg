@import moe.mchdf.web.Model.PlayerRef
@param PlayerRef player
@param int size = 22
<a class="player" href="${player.url()}">@template.tag.avatar(player = player, size = size)<span>${player.display()}</span></a>
