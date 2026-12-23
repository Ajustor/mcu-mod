# TCP relay adding a fixed delay each way: delay.py listen target seconds
import asyncio,sys,time
L,T,D=int(sys.argv[1]),int(sys.argv[2]),float(sys.argv[3])
async def pipe(r,w):
    q=asyncio.Queue()
    async def out():
        while True:
            t,b=await q.get()
            await asyncio.sleep(max(0,t-time.monotonic()))
            if b is None: w.close(); return
            w.write(b); await w.drain()
    o=asyncio.create_task(out())
    try:
        while b:=await r.read(65536): q.put_nowait((time.monotonic()+D,b))
    except OSError: pass
    q.put_nowait((time.monotonic()+D,None))
    try: await o
    except OSError: pass
async def on(r,w):
    r2,w2=await asyncio.open_connection('127.0.0.1',T); await asyncio.gather(pipe(r,w2),pipe(r2,w))
async def main():
    async with await asyncio.start_server(on,'127.0.0.1',L) as s: await s.serve_forever()
asyncio.run(main())
