<template>
  <div class="graph-canvas-container">
    <div class="graph-canvas" ref="canvasRef"></div>
    <div v-if="loading" class="loading-overlay">
      <div class="loading-spinner"></div>
      <p>加载物理引擎中...</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch, onBeforeUnmount } from 'vue';
import cytoscape from 'cytoscape';
import { styleConfig } from '../utils/cytoscapeConfig';
import * as d3 from 'd3';
import { jsPDF } from 'jspdf';
import { saveAs } from 'file-saver';

const props = defineProps<{
  elements: any[];
}>();

const loading = ref(false);

interface Relation {
  type: string;
  nodeId: string;
  nodeName: string;
  relation: string;
}

const emit = defineEmits<{
  'node-click': [nodeData: any, relations: Relation[]];
}>();

const canvasRef = ref<HTMLElement | null>(null);
let cy: any = null;
let simulation: any = null;

let d3Nodes: any[] = [];
let d3Links: any[] = [];

let waveAnimationInterval: any = null;
let pulseAnimationInterval: any = null;
let currentContainEdges: any[] = [];
let currentOtherEdges: any[] = [];
let currentIncomingEdges: any[] = [];
let draggedNode: any = null;

onBeforeUnmount(() => {
  clearEffects();
  if (simulation) {
    simulation.stop();
  }
  if (cy) {
    cy.destroy();
  }
});

// 转换数据，使用 Cytoscape 初始布局的位置
const convertToD3Format = (elements: any[], useCyPositions: boolean = false) => {
  d3Nodes = [];
  d3Links = [];
  const nodeMap = new Map();

  elements.forEach(el => {
    if (el.group === 'nodes' || !el.data.source) {
      // 如果有 Cytoscape 位置，使用它；否则随机
      let x, y;
      if (useCyPositions && cy) {
        const cyNode = cy.getElementById(el.data.id);
        if (cyNode && cyNode.length > 0) {
          const pos = cyNode.position();
          x = pos.x;
          y = pos.y;
        } else {
          x = Math.random() * 800 - 400;
          y = Math.random() * 600 - 300;
        }
      } else {
        x = Math.random() * 800 - 400;
        y = Math.random() * 600 - 300;
      }

      const node = {
        id: el.data.id,
        ...el.data,
        x: x,
        y: y,
        vx: 0,
        vy: 0,
        fx: null as number | null,
        fy: null as number | null,
        mass: el.data.level === 1 ? 3 : el.data.level === 2 ? 2 : 1
      };
      d3Nodes.push(node);
      nodeMap.set(node.id, node);
    } else {
      d3Links.push({
        source: el.data.source,
        target: el.data.target,
        relation: el.data.relation,
        id: el.data.id
      });
    }
  });

  d3Links.forEach(link => {
    link.source = nodeMap.get(link.source) || link.source;
    link.target = nodeMap.get(link.target) || link.target;
  });
};

// 初始化 D3-Force 仿真（间距调大）
const initD3Simulation = () => {
  const container = canvasRef.value;
  const width = container?.clientWidth || 800;
  const height = container?.clientHeight || 600;

  simulation = d3.forceSimulation(d3Nodes)
      .force('link', d3.forceLink(d3Links)
          .id((d: any) => d.id)
          .distance((d: any) => {
            // 间距调大：包含 180，其他 280
            return d.relation === '包含' || d.relation?.includes('包含') ? 180 : 280;
          })
          .strength((d: any) => {
            return d.relation === '包含' || d.relation?.includes('包含') ? 0.6 : 0.3;
          })
      )
      .force('charge', d3.forceManyBody()
          .strength((d: any) => -600 * d.mass) // 斥力增强
          .distanceMax(600)
      )
      .force('center', d3.forceCenter(width / 2, height / 2).strength(0.08))
      .force('collision', d3.forceCollide()
          .radius((d: any) => {
            const baseSize = d.level === 1 ? 55 : d.level === 2 ? 50 : d.level === 3 ? 47 : d.level === 4 ? 45 : d.level === 5 ? 42 : 40;
            return baseSize + 15;
          })
          .strength(0.8)
      )
      .alphaDecay(0.015) // 衰减更慢，稳定更平滑
      .velocityDecay(0.4)
      .on('tick', () => {
        if (!cy) return;
        const positions: any = {};
        d3Nodes.forEach(node => {
          positions[node.id] = { x: node.x, y: node.y };
        });
        cy.batch(() => {
          cy.nodes().positions((node: any) => positions[node.id()]);
        });
      });
};

const bindEvents = () => {
  if (!cy) return;

  // 拖动开始
  cy.on('grab', 'node', (event: any) => {
    const node = event.target;
    const nodeId = node.id();
    const d3Node = d3Nodes.find(n => n.id === nodeId);

    if (d3Node) {
      draggedNode = d3Node;
      // 固定节点，停止物理影响
      d3Node.fx = d3Node.x;
      d3Node.fy = d3Node.y;
      // 加热仿真，让其他节点响应
      simulation.alpha(0.5).restart();
    }
  });

  // 拖动中
  cy.on('drag', 'node', (event: any) => {
    if (!draggedNode) return;
    const pos = event.target.position();
    draggedNode.fx = pos.x;
    draggedNode.fy = pos.y;
    // 保持仿真运行，让其他节点跟随
    simulation.alpha(0.2);
  });

  // 拖动结束 - 关键：释放固定，让节点停在新位置
  cy.on('free', 'node', (event: any) => {
    const node = event.target;
    const nodeId = node.id();
    const d3Node = d3Nodes.find(n => n.id === nodeId);

    if (d3Node) {
      // 获取最终位置
      const finalX = d3Node.fx || d3Node.x;
      const finalY = d3Node.fy || d3Node.y;

      draggedNode = null;

      // 关键：更新节点的 x/y 为新位置，然后释放固定
      d3Node.x = finalX;
      d3Node.y = finalY;
      d3Node.fx = null;
      d3Node.fy = null;

      // 加热仿真，让其他节点重新找到平衡
      simulation.alpha(0.8).restart();
    }
  });

  // 点击特效
  cy.on('tap', 'node', (event: any) => {
    const node = event.target;
    const nodeData = node.data();

    clearClickEffects();
    node.addClass('wave-source');

    const relations: Relation[] = [];
    const containEdges: any[] = [];
    const otherEdges: any[] = [];
    const incomingEdges: any[] = [];

    node.outgoers('edge').forEach((edge: any) => {
      const targetNode = edge.target();
      if (!targetNode) return;

      const edgeData = edge.data();
      const relationType = edgeData.relation || '';

      relations.push({
        type: '出边',
        nodeId: targetNode.data().id,
        nodeName: targetNode.data().name,
        relation: relationType
      });

      if (relationType === '包含' || relationType.includes('包含')) {
        containEdges.push(edge);
      } else {
        otherEdges.push(edge);
      }
    });

    node.incomers('edge').forEach((edge: any) => {
      const sourceNode = edge.source();
      if (!sourceNode) return;

      const edgeData = edge.data();

      relations.push({
        type: '入边',
        nodeId: sourceNode.data().id,
        nodeName: sourceNode.data().name,
        relation: edgeData.relation || ''
      });

      incomingEdges.push(edge);
      edge.style({
        'line-color': '#ffa502',
        'target-arrow-color': '#ffa502',
        'width': 2.5,
        'line-style': 'solid'
      });
    });

    currentContainEdges = containEdges;
    currentOtherEdges = otherEdges;
    currentIncomingEdges = incomingEdges;

    if (containEdges.length > 0) {
      startContainWaveAnimation(containEdges);
    }
    if (otherEdges.length > 0) {
      startOtherPulseAnimation(otherEdges);
    }

    emit('node-click', nodeData, relations);
  });

  cy.on('tap', (event: any) => {
    if (event.target === cy) {
      clearClickEffects();
      emit('node-click', null, []);
    }
  });
};

const clearClickEffects = () => {
  if (waveAnimationInterval) {
    clearInterval(waveAnimationInterval);
    waveAnimationInterval = null;
  }
  if (pulseAnimationInterval) {
    clearInterval(pulseAnimationInterval);
    pulseAnimationInterval = null;
  }

  if (cy) {
    cy.nodes().removeClass('wave-source');

    currentContainEdges.forEach(edge => {
      edge.style({
        'line-dash-offset': 0,
        'width': 2,
        'line-color': '#999',
        'target-arrow-color': '#999',
        'line-style': 'solid'
      });
    });

    currentOtherEdges.forEach(edge => {
      edge.style({
        'width': 2,
        'line-color': '#999',
        'target-arrow-color': '#999',
        'line-style': 'solid'
      });
    });

    currentIncomingEdges.forEach(edge => {
      edge.style({
        'width': 2,
        'line-color': '#999',
        'target-arrow-color': '#999',
        'line-style': 'solid'
      });
    });
  }

  currentContainEdges = [];
  currentOtherEdges = [];
  currentIncomingEdges = [];
};

const clearEffects = () => {
  clearClickEffects();
};

const startContainWaveAnimation = (edges: any[]) => {
  if (!cy || edges.length === 0) return;

  let offset = 0;

  edges.forEach(edge => {
    edge.style({
      'line-style': 'dashed',
      'line-dash-pattern': [12, 6],
      'line-color': '#00d4ff',
      'target-arrow-color': '#00d4ff',
      'width': 4
    });
  });

  waveAnimationInterval = setInterval(() => {
    offset -= 3;

    edges.forEach((edge, index) => {
      const phaseOffset = offset - (index * 4);
      const pulse = Math.sin(offset / 8);

      edge.style({
        'line-dash-offset': phaseOffset,
        'width': 3.5 + pulse,
        'line-color': offset % 16 < 8 ? '#00d4ff' : '#00ffff',
        'target-arrow-color': offset % 16 < 8 ? '#00d4ff' : '#00ffff'
      });
    });
  }, 40);
};

const startOtherPulseAnimation = (edges: any[]) => {
  if (!cy || edges.length === 0) return;

  let phase = 0;

  edges.forEach(edge => {
    edge.style({
      'line-style': 'solid',
      'width': 3,
      'line-color': '#ff6b6b',
      'target-arrow-color': '#ff6b6b'
    });
  });

  pulseAnimationInterval = setInterval(() => {
    phase += 0.15;

    edges.forEach(edge => {
      const intensity = (Math.sin(phase) + 1) / 2;
      const r = 255;
      const g = Math.floor(107 - intensity * 40);
      const b = Math.floor(107 - intensity * 80);
      const color = `rgb(${r}, ${g}, ${b})`;

      edge.style({
        'line-color': color,
        'target-arrow-color': color,
        'width': 2.5 + intensity * 2
      });
    });
  }, 50);
};

// ========== 关键：先用 Cytoscape 布局稳定，再转 D3 ==========
const initGraph = () => {
  if (!canvasRef.value || props.elements.length === 0) {
    console.log('容器或数据未准备好');
    return;
  }

  loading.value = true;

  // 第一步：用 Cytoscape cose 布局获得稳定位置
  cy = cytoscape({
    container: canvasRef.value,
    elements: props.elements,
    style: styleConfig as any,
    layout: {
      name: 'cose',
      padding: 50,
      nodeRepulsion: 400000,
      idealEdgeLength: 200, // 初始间距也大一点
      numIter: 500 // 足够多的迭代次数
    }
  });

  console.log('Cytoscape 初始布局完成');

  // 第二步：用 Cytoscape 的位置初始化 D3
  convertToD3Format(props.elements, true);
  console.log('D3数据转换完成，使用Cytoscape位置');

  // 第三步：启动 D3 物理引擎
  initD3Simulation();
  bindEvents();

  // 温和启动，不要剧烈抖动
  simulation.alpha(0.3).restart();

  loading.value = false;
  console.log('D3物理引擎已启动');
};

watch(() => props.elements, (newElements) => {
  if (!canvasRef.value || newElements.length === 0) return;

  if (simulation) {
    simulation.stop();
    simulation = null;
  }
  if (cy) {
    cy.destroy();
    cy = null;
  }

  clearEffects();

  // 延迟确保DOM就绪
  setTimeout(() => {
    initGraph();
  }, 100);
}, { deep: true, immediate: true });

const resetView = () => {
  if (!simulation || !cy) return;

  // 重新居中并加热
  const container = canvasRef.value;
  const width = container?.clientWidth || 800;
  const height = container?.clientHeight || 600;

  simulation.force('center', d3.forceCenter(width / 2, height / 2).strength(0.1));
  simulation.alpha(1).restart();

  clearClickEffects();
};

const filterByLevel = (level: number) => {
  if (!cy) return;
  clearClickEffects();

  if (level === 0) {
    cy.nodes().show();
    cy.edges().show();
  } else {
    cy.nodes().hide();
    cy.edges().hide();
    const levelNodes = cy.nodes(`[level = ${level}]`);
    levelNodes.show();
  }
};

const searchNodes = (query: string) => {
  if (!cy) return;
  clearClickEffects();

  if (!query) {
    cy.nodes().show();
    cy.edges().show();
    return;
  }

  cy.nodes().hide();
  cy.edges().hide();

  const matchedNodes = cy.nodes(`[name *= "${query}"]`);
  matchedNodes.show();
  matchedNodes.connectedEdges().show();
  matchedNodes.connectedEdges().connectedNodes().show();
};

const exportGraph = (exportType: string) => {
  if (cy) {
    switch (exportType) {
      case 'png':
        exportAsPNG();
        break;
      case 'pdf':
        exportAsPDF();
        break;
      case 'json':
        exportAsJSON();
        break;
      default:
        console.error('不支持的导出类型');
    }
  }
};

const exportAsPNG = () => {
  if (cy) {
    try {
      const pngData = cy.png({
        output: 'base64',
        scale: 2,
        full: true
      });

      if (!pngData || typeof pngData !== 'string') {
        throw new Error('获取的PNG数据格式错误');
      }

      let base64Data = pngData;
      if (pngData.startsWith('data:image/png;base64,')) {
        base64Data = pngData.split(',')[1];
      }

      const byteCharacters = atob(base64Data);
      const byteNumbers = new Array(byteCharacters.length);
      for (let i = 0; i < byteCharacters.length; i++) {
        byteNumbers[i] = byteCharacters.charCodeAt(i);
      }

      const byteArray = new Uint8Array(byteNumbers);
      const blob = new Blob([byteArray], { type: 'image/png' });
      const timestamp = new Date().getTime();
      saveAs(blob, `knowledge-graph-${timestamp}.png`);
    } catch (error: any) {
      console.error('PNG导出失败:', error);
      alert('PNG导出失败，请重试\n错误原因: ' + (error.message || '未知错误'));
    }
  }
};

const exportAsPDF = () => {
  if (cy) {
    try {
      const bounds = cy.elements().boundingBox();
      const graphWidth = bounds.w;
      const graphHeight = bounds.h;
      const graphRatio = graphWidth / graphHeight;

      const pngData = cy.png({
        output: 'base64',
        scale: 2,
        full: true,
        bg: 'white'
      }) as string;

      const pdfOrientation = graphRatio > 1 ? 'l' : 'p';
      const pdf = new jsPDF(pdfOrientation, 'mm', 'a4');
      const pageWidth = pdf.internal.pageSize.getWidth();
      const pageHeight = pdf.internal.pageSize.getHeight();
      const maxWidth = pageWidth - 20;
      const maxHeight = pageHeight - 20;

      let imgWidth, imgHeight;
      const pageRatio = maxWidth / maxHeight;

      if (graphRatio > pageRatio) {
        imgWidth = maxWidth;
        imgHeight = imgWidth / graphRatio;
      } else {
        imgHeight = maxHeight;
        imgWidth = imgHeight * graphRatio;
      }

      const x = (pageWidth - imgWidth) / 2;
      const y = (pageHeight - imgHeight) / 2;

      pdf.addImage(pngData, 'PNG', x, y, imgWidth, imgHeight);
      const timestamp = new Date().getTime();
      pdf.save(`knowledge-graph-${timestamp}.pdf`);
    } catch (error: any) {
      console.error('PDF导出失败:', error);
      alert('PDF导出失败，请重试\n错误原因: ' + (error.message || '未知错误'));
    }
  }
};

const exportAsJSON = () => {
  if (cy) {
    const elements = cy.elements().jsons();
    const dataStr = JSON.stringify(elements, null, 2);
    const dataBlob = new Blob([dataStr], { type: 'application/json' });

    const link = document.createElement('a');
    link.href = URL.createObjectURL(dataBlob);
    link.download = 'knowledge-graph.json';
    link.click();
  }
};

defineExpose({
  resetView,
  filterByLevel,
  searchNodes,
  exportGraph
});
</script>

<style scoped>
.graph-canvas-container {
  width: 100%;
  height: 100%;
  margin: 0;
  padding: 0;
  overflow: hidden;
  position: relative;
}

.graph-canvas {
  width: 100%;
  height: 100%;
  margin: 0;
  padding: 0;
  overflow: hidden;
}

.loading-overlay {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: #f5f5f5;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  transition: opacity 0.3s ease;
}

.loading-spinner {
  width: 50px;
  height: 50px;
  border: 4px solid rgba(102, 126, 234, 0.3);
  border-top: 4px solid #667eea;
  border-radius: 50%;
  animation: spin 1s linear infinite;
  margin-bottom: 15px;
}

@keyframes spin {
  0% { transform: rotate(0deg); }
  100% { transform: rotate(360deg); }
}

.loading-overlay p {
  color: #667eea;
  font-size: 16px;
  font-weight: 500;
}
</style>