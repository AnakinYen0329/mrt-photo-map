import { useEffect, useState } from 'react'
import { CircleMarker, MapContainer, Popup, TileLayer, useMap } from 'react-leaflet'
import 'leaflet/dist/leaflet.css'
import type { Post, StationGroup } from '../api'
import { ApiError, groupStationsByName, isLoggedIn, listFollows, listStations, postsByStation, searchStations } from '../api'
import FollowButton from '../components/FollowButton'
import PostCard from '../components/PostCard'

interface Props {
  onNeedLogin: () => void
}

const LINE_COLORS: Record<string, string> = {
  文湖線: '#a03d2d',
  淡水信義線: '#d42c2c',
  松山新店線: '#1d7a4a',
  中和新蘆線: '#e8a020',
  板南線: '#1d5fa8',
  環狀線: '#c9a227',
}

/** 搜尋或點選車站後，把地圖飛到該站。 */
function FlyToStation({ station }: { station: StationGroup | null }) {
  const map = useMap()
  useEffect(() => {
    if (station) map.flyTo([station.latitude, station.longitude], 14)
  }, [map, station])
  return null
}

/** 地圖頁：132 筆車站以站名去重後畫成 119 個點（含環狀線），可搜尋站名。 */
export default function MapPage({ onNeedLogin }: Props) {
  const [stations, setStations] = useState<StationGroup[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState<StationGroup | null>(null)
  const [posts, setPosts] = useState<Post[]>([])
  const [postsLoading, setPostsLoading] = useState(false)
  const [postsError, setPostsError] = useState('')
  const [query, setQuery] = useState('')
  const [followedNames, setFollowedNames] = useState<Set<string>>(new Set())

  useEffect(() => {
    if (isLoggedIn()) {
      listFollows()
        .then((follows) => setFollowedNames(new Set(follows.map((f) => f.stationName))))
        .catch(() => {
          // 追蹤清單載入失敗不擋地圖，追蹤按鈕仍可操作。
        })
    }
    listStations()
      .then((all) => setStations(groupStationsByName(all)))
      .catch((e) => setError(e instanceof ApiError ? e.message : '載入車站失敗，請確認後端已啟動（Port 8083）'))
      .finally(() => setLoading(false))
  }, [])

  async function selectStation(group: StationGroup) {
    setSelected(group)
    setPostsLoading(true)
    setPostsError('')
    try {
      // 轉乘站可能有兩個 station id（例如中山 R11、G14），兩邊的照片都要查，再合併。
      const all = (await Promise.all(group.ids.map((id) => postsByStation(id)))).flat()
      const seen = new Set<number>()
      const merged = all
        .filter((p) => (seen.has(p.id) ? false : (seen.add(p.id), true)))
        .sort((a, b) => +new Date(b.createdAt) - +new Date(a.createdAt))
      setPosts(merged)
    } catch (e) {
      setPostsError(e instanceof ApiError ? e.message : '載入照片失敗')
    } finally {
      setPostsLoading(false)
    }
  }

  const results = searchStations(stations, query)

  function pickSearchResult(group: StationGroup) {
    setQuery('')
    void selectStation(group)
  }

  function updatePost(updated: Post) {
    setPosts((prev) => prev.map((p) => (p.id === updated.id ? updated : p)))
  }

  function removePost(postId: number) {
    setPosts((prev) => prev.filter((p) => p.id !== postId))
  }

  if (loading) return <p>載入車站中…</p>
  if (error) return <p className="error">{error}</p>

  return (
    <div>
      <p className="page-hint">點地圖上的車站，或搜尋站名，看大家在那站拍的照片。共 {stations.length} 個車站（含環狀線）。</p>
      <div className="station-search">
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="搜尋車站：站名、路線或代碼（例如 十四張、環狀線、Y08）"
          aria-label="搜尋車站"
        />
        {query.trim() && results.length === 0 && <p className="page-hint">找不到符合「{query.trim()}」的車站。</p>}
        {results.length > 0 && (
          <ul className="search-results">
            {results.map((s) => (
              <li key={s.name}>
                <button type="button" onClick={() => pickSearchResult(s)}>
                  <strong>{s.name}</strong>
                  <span>
                    {' '}
                    · {s.lines.join('／')} · {s.codes.join('、')}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </div>
      <MapContainer center={[25.0478, 121.5319]} zoom={12} className="map">
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
          url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        <FlyToStation station={selected} />
        {stations.map((s) => (
          <CircleMarker
            key={s.name}
            center={[s.latitude, s.longitude]}
            radius={7}
            pathOptions={{ color: LINE_COLORS[s.line] ?? '#555', fillColor: LINE_COLORS[s.line] ?? '#555', fillOpacity: 0.8 }}
            eventHandlers={{ click: () => selectStation(s) }}
          >
            <Popup>
              <strong>{s.name}</strong>
              <br />
              {s.lines.join('／')} · {s.codes.join('、')}
              <br />
              <button type="button" onClick={() => selectStation(s)}>
                看這站的照片
              </button>
            </Popup>
          </CircleMarker>
        ))}
      </MapContainer>

      {selected && (
        <section className="station-posts">
          <h2>
            {selected.name}站的照片
            <span className="station-line">
              {' '}
              · {selected.lines.join('／')} · {selected.codes.join('、')}
            </span>
          </h2>
          <p>
            <FollowButton
              stationId={selected.ids[0]}
              stationName={selected.name}
              following={followedNames.has(selected.name)}
              onChanged={(following) =>
                setFollowedNames((prev) => {
                  const next = new Set(prev)
                  if (following) next.add(selected.name)
                  else next.delete(selected.name)
                  return next
                })
              }
              onNeedLogin={onNeedLogin}
            />
          </p>
          {postsLoading && <p>載入照片中…</p>}
          {postsError && <p className="error">{postsError}</p>}
          {!postsLoading && !postsError && posts.length === 0 && <p>這站還沒有人上傳照片，快來當第一個！</p>}
          {posts.map((p) => (
            <PostCard key={p.id} post={p} onChanged={updatePost} onNeedLogin={onNeedLogin} onDeleted={removePost} />
          ))}
        </section>
      )}
    </div>
  )
}
