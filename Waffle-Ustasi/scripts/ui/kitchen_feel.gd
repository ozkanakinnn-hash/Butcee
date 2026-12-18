extends RefCounted
## Pure geometry used by the visible kitchen. No timers, inventory or game mutations.
const BOWL_CENTER:=Vector2(122,540)
const STIR_RADIUS:=74.0
const SAUCE_STEP:=0.085
const MAX_SAUCE_POINTS:=64

static func stir_step(previous:Vector2,next:Vector2)->float:
	var a:=previous-BOWL_CENTER
	var b:=next-BOWL_CENTER
	if a.length()<12 or b.length()<12 or a.length()>STIR_RADIUS or b.length()>STIR_RADIUS:return 0.0
	if previous.distance_to(next)<=4:return 0.0
	return absf(a.angle_to(b))

## The lip follows the tilt, with a curved progressive flow and a draining tail.
static func pour_pose(from:Vector2,target:Vector2,p:float)->Dictionary:
	var u:=clampf(p,0,1)
	var arrival:=Vector2(target.x-6,target.y-77)
	var center:=from.lerp(arrival,smoothstep(0.0,0.25,u))-Vector2(0,18*sin(smoothstep(0.0,0.25,u)*PI))
	var tilt:=-0.88*smoothstep(0.18,0.32,u)*(1.0-smoothstep(0.78,1.0,u))
	center=center.lerp(Vector2(target.x+21,target.y-106),smoothstep(0.83,1.0,u))
	var lip:=center+Vector2(-12,12).rotated(tilt)
	var front:=smoothstep(0.27,0.40,u)
	var tail:=smoothstep(0.71,0.91,u)
	return {"center":center,"tilt":tilt,"lip":lip,"front":front,"tail":tail,
		"fill":smoothstep(0.39,0.88,u),"width":maxf(0.0,sin(clampf((u-0.27)/0.64,0,1)*PI))}

static func stream_point(lip:Vector2,target:Vector2,f:float,clock:float)->Vector2:
	var q:=clampf(f,0,1)
	return Vector2(lerpf(lip.x,target.x,q)+sin(q*PI)*sin(clock*14+q*5)*3.0,
		lerpf(lip.y,target.y,q*q))

## Sample coarse touch events into a continuous bounded normalized path.
## Convex-unit-disc interpolation keeps every sample on the waffle.
static func append_sauce(path:Array,point:Vector2,display_scale:float=1.0)->void:
	if point.length_squared()>1.00001 or path.size()>=MAX_SAUCE_POINTS:return
	if path.is_empty():path.append([point.x,point.y]);return
	var previous:=Vector2(float(path[-1][0]),float(path[-1][1]))
	var distance:=previous.distance_to(point)
	var scale_:=maxf(0.1,display_scale)
	if distance<0.045/scale_:return
	var count:=mini(MAX_SAUCE_POINTS-path.size(),maxi(1,ceili(distance*scale_/SAUCE_STEP)))
	for j in range(1,count+1):
		var pt:=previous.lerp(point,float(j)/count)
		path.append([pt.x,pt.y])

static func fold_pose(p:float)->Dictionary:
	# The upper half hinges toward the player: edge-on at 90 degrees.
	var a:=PI*smoothstep(0.04,0.96,clampf(p,0,1))
	return {"angle":a,"height":absf(cos(a)),"front":a>=PI/2,"lift":sin(a)}

