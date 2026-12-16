@import moe.mchdf.web.Names
@param Names.Power power
@param int count = 1
@param boolean maxed = false
<span class="power r-${power.rarity().css}${maxed ? " maxed" : ""}" title="${power.rarity().label} · ${power.text()}">${power.name()}@if(count > 1)<b>×${count}</b>@endif</span>
