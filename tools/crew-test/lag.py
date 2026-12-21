"""Loopback TCP and UDP delay relay for both clients."""
import asyncio
import sys

delay = float(sys.argv[1])/1000
every = int(sys.argv[2]) if len(sys.argv)>2 else 0
counts = {}

def drop(client, direction):
    key = (client, direction)
    total, lost = counts.get(key, (0, 0))
    total += 1
    discard = every>1 and total%every==0
    lost += int(discard)
    counts[key] = (total, lost)
    if total%50==0:
        print('LOSS',client[1],direction,total,lost,flush=True)
    return discard

async def pipe(reader, writer):
    loop = asyncio.get_running_loop()
    queue = asyncio.Queue(256)
    async def send():
        while True:
            at, buf = await queue.get()
            await asyncio.sleep(max(0, at-loop.time()))
            if not buf:
                writer.close()
                return
            writer.write(buf)
            await writer.drain()
    async def receive():
        while True:
            buf = await reader.read(65536)
            await queue.put((loop.time()+delay, buf))
            if not buf:
                return
    await asyncio.gather(receive(),send())

async def connect(reader, writer):
    upstream, out = await asyncio.open_connection('127.0.0.1',25584)
    print('Connected',writer.get_extra_info('peername'),'delay per direction',delay,flush=True)
    try:
        await asyncio.gather(pipe(reader,out),pipe(upstream,writer))
    except ConnectionResetError:
        print('Client connection closed',writer.get_extra_info('peername'),flush=True)
    finally:
        writer.close()
        out.close()

class Replies(asyncio.DatagramProtocol):
    def __init__(self, relay, client):
        self.relay, self.client = relay, client

    def datagram_received(self, data, addr):
        if drop(self.client,'down'): return
        asyncio.get_running_loop().call_later(delay, self.relay.sendto, data, self.client)

class Relay(asyncio.DatagramProtocol):
    def connection_made(self, transport):
        self.transport = transport
        self.routes = {}

    async def route(self, client):
        print('UDP', client, flush=True)
        return await asyncio.get_running_loop().create_datagram_endpoint(
            lambda: Replies(self.transport, client), remote_addr=('127.0.0.1',25584))

    async def forward(self, data, client):
        upstream,_ = await self.routes[client]
        asyncio.get_running_loop().call_later(delay, upstream.sendto, data)

    def datagram_received(self, data, client):
        if drop(client,'up'): return
        if client not in self.routes:
            self.routes[client] = asyncio.create_task(self.route(client))
        asyncio.create_task(self.forward(data,client))

async def main():
    await asyncio.get_running_loop().create_datagram_endpoint(Relay, local_addr=('127.0.0.1',25585))
    server = await asyncio.start_server(connect,'127.0.0.1',25585)
    async with server:
        await asyncio.sleep(600)

asyncio.run(main())
