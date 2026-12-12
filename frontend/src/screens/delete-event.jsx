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
const imgPill = `/assets/figma-v2/pill-white-calendar.svg`;
export default function Component083() {
  return <div className="design-1" data-node-id="179:7758" data-name="08-3 일정 삭제 확인">
      <div className="design-2" data-node-id="179:7759" data-name="Status Bar">
        <div className="design-3" data-node-id="I179:7759;486:2224" data-name="Status">
          <div className="design-3" data-node-id="I179:7759;486:2225" data-name="status/dark">
            <div className="design-4" data-node-id="I179:7759;486:2226" data-name="status/dark (Background/Mask)">
              <img alt="" className="design-5" src={imgStatusDarkBackgroundMask} />
            </div>
            <div className="design-6" data-node-id="I179:7759;486:2227" data-name="status/dark">
              <div className="design-7" data-node-id="I179:7759;486:2228" data-name="Status Icons">
                <div className="design-8" data-node-id="I179:7759;486:2229" data-name="Network Signal / Dark">
                  <img alt="" className="design-5" src={imgNetworkSignalDark} />
                </div>
                <div className="design-9" data-node-id="I179:7759;486:2238" data-name="WiFi Signal / Dark">
                  <img alt="" className="design-5" src={imgWiFiSignalDark} />
                </div>
                <div className="design-10" data-node-id="I179:7759;486:2243" data-name="Battery / Dark">
                  <img alt="" className="design-5" src={imgBatteryDark} />
                </div>
              </div>
              <div className="design-11" data-node-id="I179:7759;486:2249" data-name="Time / Dark">
                <div className="design-12" data-node-id="I179:7759;486:2250" data-name="Time / Dark (Background/Mask)">
                  <img alt="" className="design-5" src={imgTimeDarkBackgroundMask} />
                </div>
                <div className="design-13" data-node-id="I179:7759;486:2251" data-name="Time / Dark">
                  <div className="design-14" data-node-id="I179:7759;486:2252" data-name="9:41">
                    <img alt="" className="design-5" src={img941} />
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
      <div className="design-401" data-node-id="179:7760" data-name="Content">
        <div className="design-16" data-node-id="179:7761" data-name="Header">
          <a className="design-17" data-node-id="179:7762" data-name="뒤로 버튼">
            <div className="design-18" data-node-id="179:7763" data-name="icon/chevL">
              <img alt="" className="design-5" src={imgIconChevL} />
            </div>
          </a>
          <p className="design-19" data-node-id="179:7765">
            일정 상세
          </p>
        </div>
        <div className="design-402" data-node-id="179:7766" data-name="제목">
          <div className="design-353" data-node-id="179:7767" data-name="icon">
            <div className="design-61" data-node-id="220:6493" data-name="pill">
              <img alt="" className="design-5" src={imgPill} />
            </div>
          </div>
          <p className="design-129" data-node-id="179:7772">
            저녁 약 복용
          </p>
        </div>
        <div className="design-403" data-node-id="179:7773" data-name="정보">
          <div className="design-404" data-node-id="179:7774" data-name="row">
            <p className="design-405" data-node-id="179:7775">
              날짜
            </p>
            <p className="design-122" data-node-id="179:7776">
              10월 18일
            </p>
          </div>
          <div className="design-65" data-node-id="179:7777" data-name="divider" />
          <div className="design-404" data-node-id="179:7778" data-name="row">
            <p className="design-405" data-node-id="179:7779">
              시간
            </p>
            <p className="design-122" data-node-id="179:7780">
              오후 7:00
            </p>
          </div>
          <div className="design-65" data-node-id="179:7781" data-name="divider" />
          <div className="design-404" data-node-id="179:7782" data-name="row">
            <p className="design-405" data-node-id="179:7783">
              반복
            </p>
            <p className="design-122" data-node-id="179:7784">
              매일
            </p>
          </div>
          <div className="design-65" data-node-id="179:7785" data-name="divider" />
          <div className="design-404" data-node-id="179:7786" data-name="row">
            <p className="design-405" data-node-id="179:7787">
              알림
            </p>
            <p className="design-122" data-node-id="179:7788">
              30분 전
            </p>
          </div>
        </div>
        <div className="design-45" data-node-id="179:7789" data-name="spacer" />
        <a className="design-124" data-node-id="179:7790" data-name="Button (앱 화면)">
          <p className="design-125" data-node-id="I179:7790;24:968">
            수정하기
          </p>
        </a>
        <div className="design-284" data-node-id="179:7791" data-name="Button (앱 화면)">
          <p className="design-281" data-node-id="I179:7791;24:970">
            삭제
          </p>
        </div>
      </div>
      <div className="design-407" data-node-id="179:7792" data-name="dim" />
      <div className="design-408" data-node-id="179:7793" data-name="삭제 확인 창">
        <p className="design-409" data-node-id="179:7794">
          이 일정을 지울까요?
        </p>
        <div className="design-289" data-node-id="179:7795">
          <p className="design-115">“저녁 약 복용”이 캘린더에서</p>
          <p className="design-116">사라져요.</p>
        </div>
        <div className="design-410" data-node-id="179:7796" data-name="버튼">
          <a className="design-374" data-node-id="179:7797" data-name="Button (앱 화면)">
            <p className="design-47" data-node-id="I179:7797;24:970">
              취소
            </p>
          </a>
          <a className="design-375" data-node-id="179:7798" data-name="Button (앱 화면)">
            <p className="design-125" data-node-id="I179:7798;24:968">
              삭제
            </p>
          </a>
        </div>
      </div>
    </div>;
}
