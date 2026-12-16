@import moe.mchdf.web.Model.PlayerRef
@param PlayerRef player
@param int size = 24
<span class="avatar" style="--s:${size}px;--h:${Math.floorMod(player.name().hashCode(), 360)}" aria-hidden="true">${player.name().substring(0, 1).toUpperCase()}<img src="${player.head()}" alt="" width="${size}" height="${size}" loading="lazy" onerror="this.remove()"></span>
