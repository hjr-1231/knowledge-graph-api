// 布局配置
export const layoutConfig = {
  name: 'cose',
  idealEdgeLength: 180,
  nodeOverlap: 10,
  refresh: 20,
  fit: true,
  padding: 50,
  randomize: false,
  componentSpacing: 100,
  nodeRepulsion: 400000,
  edgeElasticity: 100,
  nestingFactor: 5,
  gravity: 0.025,
  numIter: 1000,
  initialTemp: 200,
  coolingFactor: 0.95,
  minTemp: 1.0
};

// 样式配置
export const styleConfig = [
  // 节点样式
  {
    selector: 'node',
    style: {
      'shape': 'circle',
      'width': 80,
      'height': 80,
      'font-size': 12,
      'text-valign': 'center',
      'text-halign': 'center',
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'background-color': '#795548', // 默认浅棕色
      'color': '#000'
    }
  },

  // 有name属性的节点显示标签
  {
    selector: 'node[name]',
    style: {
      'label': 'data(name)'
    }
  },

  // 1级节点（根节点）
  {
    selector: 'node[?level][level = 1]',
    style: {
      'background-color': '#0df116', // 绿色
      'width': 100,
      'height': 100,
      'font-size': 14,
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'color': '#000'
    }
  },

  // 2级节点
  {
    selector: 'node[?level][level = 2]',
    style: {
      'background-color': '#dc80ec', // 浅紫色
      'width': 90,
      'height': 90,
      'font-size': 13,
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'color': '#000'
    }
  },

  // 3级节点
  {
    selector: 'node[?level][level = 3]',
    style: {
      'background-color': '#f1abc2', // 浅粉色
      'width': 85,
      'height': 85,
      'font-size': 12,
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'color': '#000'
    }
  },

  // 4级节点
  {
    selector: 'node[?level][level = 4]',
    style: {
      'background-color': '#7ab5e4', // 浅蓝色
      'width': 80,
      'height': 80,
      'font-size': 11,
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'color': '#000'
    }
  },

  // 5级节点
  {
    selector: 'node[?level][level = 5]',
    style: {
      'background-color': '#e8cc7a', // 浅黄色
      'width': 75,
      'height': 75,
      'font-size': 11,
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'color': '#000'
    }
  },

  // 6级节点
  {
    selector: 'node[?level][level = 6]',
    style: {
      'background-color': '#d6a695', // 浅棕色
      'width': 70,
      'height': 70,
      'font-size': 10,
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'color': '#000'
    }
  },

  // 边样式
  {
    selector: 'edge',
    style: {
      'width': 2,
      'line-color': '#999',
      'target-arrow-color': '#999',
      'target-arrow-shape': 'triangle',
      'curve-style': 'bezier',
      'label': 'data(relation)',
      'font-size': 10,
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'text-background-color': '#fff',
      'text-background-opacity': 0.8,
      'text-background-padding': 3,
      'text-background-shape': 'roundrectangle',
      'text-wrap': 'wrap',
      'text-max-width': 100
    }
  },

  // 选中节点样式
  {
    selector: 'node:selected',
    style: {
      'background-color': '#667eea',
      'text-outline-width': 0,
      'text-outline-color': '#fff',
      'color': '#000'
    }
  },

  // 选中边样式
  {
    selector: 'edge:selected',
    style: {
      'width': 3,
      'line-color': '#667eea',
      'target-arrow-color': '#667eea'
    }
  }
];