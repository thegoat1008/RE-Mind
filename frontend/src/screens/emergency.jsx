/** @jsxRuntime classic */
/** @jsx h */
/** @jsxFrag Fragment */
import { h, Fragment } from '../designRuntime.jsx'

const imgStatusDarkBackgroundMask = `/assets/figma-v2/c9227.svg`;
const imgNetworkSignalDark = `/assets/figma-v2/4c652.svg`;
const imgWiFiSignalDark = `/assets/figma-v2/f883c.svg`;
const imgBatteryDark = `/assets/figma-v2/9efe4.svg`;
const imgTimeDarkBackgroundMask = `/assets/figma-v2/f965f.svg`;
const img941 = `/assets/figma-v2/a1382.svg`;
const imgIconChevL = `/assets/figma-v2/905bb.svg`;
const imgPhone = `/assets/figma-v2/367f7.svg`;
const emergencyItems = [
  { id: '119', title: '쓰러지거나 크게 다쳤어요', details: ['119 구급 신고'], phone: '119' },
  { id: 'lost', title: '환자가 길을 잃었어요', details: ['경찰 112 · 실종 신고 182'], phone: '112' },
  { id: 'care', title: '돌봄이 막막해요', details: ['치매상담콜센터 1899-9988', '24시간 365일'], phone: '1899-9988' },
  { id: 'medicine', title: '약을 잘못 드셨어요', details: ['119 또는 가까운 약국·병원에', '먼저 문의하세요'], phone: '119' },
  { id: 'mental', title: '제 마음이 너무 힘들어요', details: ['마음 상담 109 · 1577-0199', '24시간'], phone: '109' },
]
export default function Component114() {
  return <div className="design-1" data-node-id="179:7145" data-name="11-4 긴급 안내">
      <div className="design-2" data-node-id="179:7146" data-name="Status Bar">
        <div className="design-3" data-node-id="I179:7146;486:2224" data-name="Status">
          <div className="design-3" data-node-id="I179:7146;486:2225" data-name="status/dark">
            <div className="design-4" data-node-id="I179:7146;486:2226" data-name="status/dark (Background/Mask)">
              <img alt="" className="design-5" src={imgStatusDarkBackgroundMask} />
            </div>
            <div className="design-6" data-node-id="I179:7146;486:2227" data-name="status/dark">
              <div className="design-7" data-node-id="I179:7146;486:2228" data-name="Status Icons">
                <div className="design-8" data-node-id="I179:7146;486:2229" data-name="Network Signal / Dark">
                  <img alt="" className="design-5" src={imgNetworkSignalDark} />
                </div>
                <div className="design-9" data-node-id="I179:7146;486:2238" data-name="WiFi Signal / Dark">
                  <img alt="" className="design-5" src={imgWiFiSignalDark} />
                </div>
                <div className="design-10" data-node-id="I179:7146;486:2243" data-name="Battery / Dark">
                  <img alt="" className="design-5" src={imgBatteryDark} />
                </div>
              </div>
              <div className="design-11" data-node-id="I179:7146;486:2249" data-name="Time / Dark">
                <div className="design-12" data-node-id="I179:7146;486:2250" data-name="Time / Dark (Background/Mask)">
                  <img alt="" className="design-5" src={imgTimeDarkBackgroundMask} />
                </div>
                <div className="design-13" data-node-id="I179:7146;486:2251" data-name="Time / Dark">
                  <div className="design-14" data-node-id="I179:7146;486:2252" data-name="9:41">
                    <img alt="" className="design-5" src={img941} />
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
      <div className="design-15" data-node-id="179:7147" data-name="Content">
        <div className="design-16" data-node-id="179:7148" data-name="Header">
          <a className="design-17" data-node-id="179:7149" data-name="뒤로 버튼">
            <div className="design-18" data-node-id="179:7150" data-name="icon/chevL"><img alt="" className="design-5" src={imgIconChevL} /></div>
          </a>
          <p className="design-19" data-node-id="179:7152">긴급 안내</p>
        </div>
        <div className="emergency-list" data-name="긴급 연락처">
          {emergencyItems.map((item) => <div className="emergency-card" data-name="row" key={item.id}>
            <div className="emergency-card-text">
              <p className="emergency-card-title">{item.title}</p>
              <div className="emergency-card-details">{item.details.map((line) => <p key={line}>{line}</p>)}</div>
            </div>
            <button type="button" className="emergency-call" data-name="전화 버튼" data-node-id={`emergency-${item.id}`}
              aria-label={`${item.title}: ${item.phone} 전화`} onClick={() => { window.location.href = `tel:${item.phone}` }}>
              <img alt="" src={imgPhone} /><span>전화</span>
            </button>
          </div>)}
        </div>
      </div>
    </div>;
}
